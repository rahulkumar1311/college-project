package com.rahul.jodaan.service;

import com.rahul.jodaan.connector.AdzunaConnector;
import com.rahul.jodaan.connector.ArbeitnowConnector;
import com.rahul.jodaan.connector.AshbyConnector;
import com.rahul.jodaan.connector.CodeforcesContestConnector;
import com.rahul.jodaan.connector.CustomPermittedFeedConnector;
import com.rahul.jodaan.connector.GreenhouseConnector;
import com.rahul.jodaan.connector.JobicyConnector;
import com.rahul.jodaan.connector.KaggleConnector;
import com.rahul.jodaan.connector.LeverConnector;
import com.rahul.jodaan.connector.OpportunitySourceConnector;
import com.rahul.jodaan.connector.RemoteOkConnector;
import com.rahul.jodaan.connector.RemotiveConnector;
import com.rahul.jodaan.connector.WeWorkRemotelyRssConnector;
import com.rahul.jodaan.model.CompanyWatchlistItem;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunityEligibility;
import com.rahul.jodaan.model.PermittedFeed;
import com.rahul.jodaan.model.SourceSyncRun;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.repository.LiveOpportunityRepository;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Orchestrates permitted live opportunity collection, cache freshness checks,
 * cross-source Jaccard deduplication, expiry deactivation, and eligibility extraction.
 */
public class LiveOpportunitySyncService {

    private final LiveOpportunityRepository repo = new LiveOpportunityRepository();
    private final EligibilityExtractor extractor = new EligibilityExtractor();
    private final SourceAuthConfig authConfig;

    public LiveOpportunitySyncService(SourceAuthConfig authConfig) {
        this.authConfig = authConfig;
    }

    public List<OpportunitySourceConnector> getBuiltInConnectors() {
        List<OpportunitySourceConnector> list = new ArrayList<>();
        list.add(new RemotiveConnector());
        list.add(new ArbeitnowConnector());
        list.add(new RemoteOkConnector());
        list.add(new JobicyConnector());
        list.add(new WeWorkRemotelyRssConnector());
        list.add(new CodeforcesContestConnector());
        list.add(new AdzunaConnector(authConfig));
        list.add(new KaggleConnector(authConfig));
        return list;
    }

    public List<OpportunitySourceConnector> getWatchlistAndFeedConnectors() {
        List<OpportunitySourceConnector> list = new ArrayList<>();
        for (CompanyWatchlistItem c : repo.findActiveCompanyWatchlist()) {
            switch (c.getAtsType().toUpperCase(Locale.ROOT)) {
                case "GREENHOUSE" -> list.add(new GreenhouseConnector(c.getCompanyName(), c.getBoardToken()));
                case "LEVER" -> list.add(new LeverConnector(c.getCompanyName(), c.getBoardToken()));
                case "ASHBY" -> list.add(new AshbyConnector(c.getCompanyName(), c.getBoardToken()));
                default -> {}
            }
        }
        for (PermittedFeed f : repo.findActivePermittedFeeds()) {
            list.add(new CustomPermittedFeedConnector(f));
        }
        return list;
    }

    public List<SourceSyncRun> syncAllPermitted(boolean forceSync) {
        List<SourceSyncRun> runs = new ArrayList<>();
        List<OpportunitySourceConnector> all = new ArrayList<>(getBuiltInConnectors());
        all.addAll(getWatchlistAndFeedConnectors());

        for (OpportunitySourceConnector c : all) {
            if (!c.isConfigured()) continue;
            runs.add(syncConnector(c, forceSync, 6));
        }
        return runs;
    }

    public SourceSyncRun syncConnector(OpportunitySourceConnector connector, boolean forceSync, int cacheHours) {
        SourceSyncRun run = new SourceSyncRun();
        run.setSourceName(connector.sourceName());
        run.setStartedAt(LocalDateTime.now().withNano(0).toString());

        if (!connector.isConfigured()) {
            run.setStatus("SKIPPED_UNCONFIGURED");
            run.setFinishedAt(LocalDateTime.now().withNano(0).toString());
            run.setErrorMessage("Connector disabled until API keys/config are set.");
            return run;
        }

        if (!forceSync) {
            String lastIso = repo.getLastSuccessfulSyncTime(connector.sourceName());
            if (lastIso != null) {
                try {
                    long hrs = Duration.between(LocalDateTime.parse(lastIso), LocalDateTime.now()).toHours();
                    if (hrs < cacheHours) {
                        run.setStatus("SKIPPED_FRESH");
                        run.setFinishedAt(LocalDateTime.now().withNano(0).toString());
                        return run;
                    }
                } catch (Exception ignored) {}
            }
        }

        try {
            List<Opportunity> fetched = connector.fetchOpportunities();
            ingestNormalizedOpportunities(fetched, connector.attributionText(), run);
            run.setStatus("SUCCESS");
        } catch (Exception e) {
            // Keep cached data on failure!
            run.setStatus("FAILED");
            run.setErrorMessage(e.getMessage());
        }
        run.setFinishedAt(LocalDateTime.now().withNano(0).toString());
        repo.saveSyncRun(run);
        return run;
    }

    public void ingestNormalizedOpportunities(List<Opportunity> incoming, String attribution, SourceSyncRun run) {
        int expired = repo.markExpiredOpportunities();
        run.setExpiredCount(expired);
        run.setFetchedCount(incoming.size());

        List<Opportunity> existingActive = repo.findAllActiveSummaries();
        int inserted = 0;
        int updated = 0;
        int duplicates = 0;

        for (Opportunity o : incoming) {
            if (o.getTitle() == null || o.getTitle().isBlank()
                    || o.getOrganization() == null || o.getOrganization().isBlank()
                    || o.getSourceUrl() == null || o.getSourceUrl().isBlank()) {
                continue;
            }
            if (o.getDeadline() != null && o.getDeadline().compareTo(LocalDate.now().toString()) < 0) {
                o.setStatus("EXPIRED");
            } else {
                o.setStatus("ACTIVE");
            }
            o.setRawPayloadHash(DatabaseManager.sha256(o.getTitle() + "|" + o.getOrganization() + "|" + o.getSourceUrl()));

            // 1. Same-source (source_name + external_id) check
            Integer sameId = repo.findBySourceAndExternalId(o.getSourceName(), o.getExternalId());
            if (sameId != null) {
                repo.updateLiveOpportunity(sameId, o);
                OpportunityEligibility el = extractor.extract(o);
                el.setOpportunityId(sameId);
                repo.saveEligibility(el);
                updated++;
                continue;
            }

            // 2. Cross-source duplicate detection (normalized org + title Jaccard >= 0.78)
            Opportunity dupTarget = findCrossSourceDuplicate(o, existingActive);
            if (dupTarget != null) {
                repo.addDuplicateSourceLink(dupTarget.getId(), o.getSourceName(), o.getExternalId(), o.getSourceUrl(), attribution);
                duplicates++;
                continue;
            }

            // 3. Insert new normalized opportunity & extract eligibility
            int newId = repo.insertLiveOpportunity(o);
            o.setId(newId);
            OpportunityEligibility el = extractor.extract(o);
            el.setOpportunityId(newId);
            repo.saveEligibility(el);
            existingActive.add(o);
            inserted++;
        }

        run.setInsertedCount(inserted);
        run.setUpdatedCount(updated);
        run.setDuplicateCount(duplicates);
    }

    public int submitManualOrOrganizerListing(Opportunity o, boolean rightsConfirmed) {
        if (!rightsConfirmed) {
            throw new IllegalArgumentException("You must confirm permission/rights to publish this listing.");
        }
        if (o.getTitle() == null || o.getTitle().isBlank()
                || o.getOrganization() == null || o.getOrganization().isBlank()
                || !new OpportunityImportService().isValidHttpUrl(o.getSourceUrl())) {
            throw new IllegalArgumentException("Title, Organization, and valid http/https Source URL are required.");
        }
        if (o.getDeadline() != null && !o.getDeadline().isBlank()) {
            try {
                LocalDate deadline = LocalDate.parse(o.getDeadline().strip());
                if (deadline.isBefore(LocalDate.now())) throw new IllegalArgumentException("Choose today or a later deadline.");
                o.setDeadline(deadline.toString());
            } catch (java.time.format.DateTimeParseException e) {
                throw new IllegalArgumentException("Enter the deadline as YYYY-MM-DD.");
            }
        }
        o.setLive(true);
        o.setStatus("ACTIVE");
        int id = repo.insertLiveOpportunity(o);
        o.setId(id);
        OpportunityEligibility el = extractor.extract(o);
        el.setOpportunityId(id);
        el.setExtractionMethod("MANUAL");
        repo.saveEligibility(el);
        return id;
    }

    public Opportunity findCrossSourceDuplicate(Opportunity candidate, List<Opportunity> existing) {
        String candOrg = normalize(candidate.getOrganization());
        String candTitle = normalize(candidate.getTitle());
        for (Opportunity ex : existing) {
            if (ex.getSourceName() != null && ex.getSourceName().equalsIgnoreCase(candidate.getSourceName())) {
                continue;
            }
            if (!candOrg.equals(normalize(ex.getOrganization()))) continue;
            double sim = jaccardSimilarity(candTitle, normalize(ex.getTitle()));
            if (sim >= 0.78) {
                return ex;
            }
        }
        return null;
    }

    public static double jaccardSimilarity(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> s1 = new HashSet<>(Arrays.asList(a.split("\\s+")));
        Set<String> s2 = new HashSet<>(Arrays.asList(b.split("\\s+")));
        Set<String> inter = new HashSet<>(s1);
        inter.retainAll(s2);
        Set<String> union = new HashSet<>(s1);
        union.addAll(s2);
        return union.isEmpty() ? 0.0 : (double) inter.size() / union.size();
    }

    public static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").trim().replaceAll("\\s+", " ");
    }

    public LiveOpportunityRepository getRepository() { return repo; }
    public EligibilityExtractor getExtractor() { return extractor; }
}
