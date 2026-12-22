package com.rahul.jodaan.service;

import com.rahul.jodaan.model.ImportBatch;
import com.rahul.jodaan.model.ImportedOpportunity;
import com.rahul.jodaan.model.OpportunitySource;
import com.rahul.jodaan.repository.SourceRepository;
import com.rahul.jodaan.util.CsvReader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles local CSV and JSON opportunity imports, field validation,
 * text normalization, and trust-based cross-source deduplication.
 */
public class OpportunityImportService {

    private final SourceRepository sourceRepository = new SourceRepository();

    public String normalizeText(String input) {
        if (input == null) return "";
        return input.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    public String computeDuplicateGroupId(String title, String organization, String deadline) {
        String d = deadline == null ? "" : deadline.trim();
        return normalizeText(title) + "|" + normalizeText(organization) + "|" + d;
    }

    public int trustRank(String trustLevel) {
        if (trustLevel == null) return 1;
        return switch (trustLevel.trim().toLowerCase(Locale.ROOT)) {
            case "high" -> 3;
            case "medium" -> 2;
            default -> 1;
        };
    }

    public ImportBatch importFromCsv(Path filePath, int sourceId) throws IOException {
        List<String[]> rows = CsvReader.readFromFile(filePath);
        List<Map<String, String>> records = new ArrayList<>();
        if (rows.size() > 1) {
            String[] headers = rows.get(0);
            for (int i = 1; i < rows.size(); i++) {
                String[] row = rows.get(i);
                Map<String, String> map = new LinkedHashMap<>();
                for (int c = 0; c < headers.length && c < row.length; c++) {
                    map.put(headers[c].trim().toLowerCase(Locale.ROOT), row[c].trim());
                }
                records.add(map);
            }
        }
        return processImportRecords(records, filePath.getFileName().toString(), "CSV", sourceId);
    }

    public ImportBatch importFromJson(Path filePath, int sourceId) throws IOException {
        String json = Files.readString(filePath, StandardCharsets.UTF_8);
        List<Map<String, String>> records = parseJsonArrayOfObjects(json);
        return processImportRecords(records, filePath.getFileName().toString(), "JSON", sourceId);
    }

    public ImportBatch processImportRecords(List<Map<String, String>> records, String fileName, String format, int sourceId) {
        OpportunitySource source = sourceRepository.findSourceById(sourceId);
        if (source == null) {
            throw new IllegalArgumentException("Unknown opportunity source ID: " + sourceId);
        }

        int total = records.size();
        int imported = 0;
        int duplicates = 0;
        int rejected = 0;
        int imagesImported = 0;
        int imagesMissing = 0;
        List<String> errors = new ArrayList<>();
        String today = LocalDate.now().toString();

        for (int i = 0; i < records.size(); i++) {
            Map<String, String> row = records.get(i);
            String title = getOrEmpty(row, "title");
            String org = getOrEmpty(row, "organization");
            String type = getOrEmpty(row, "type");
            String deadline = getOrEmpty(row, "deadline");

            if (title.isEmpty() || org.isEmpty() || type.isEmpty() || !isValidIsoDate(deadline)) {
                rejected++;
                errors.add("Row " + (i + 1) + ": missing title/organization/type or invalid deadline (yyyy-MM-dd)");
                continue;
            }

            String posterUrl = getOrEmpty(row, "poster_image_url");
            String logoUrl = getOrEmpty(row, "logo_image_url");
            String posterPath = getOrEmpty(row, "poster_image_path");
            String logoPath = getOrEmpty(row, "logo_image_path");

            if ((!posterUrl.isEmpty() && !isValidHttpUrl(posterUrl)) || (!logoUrl.isEmpty() && !isValidHttpUrl(logoUrl))) {
                rejected++;
                errors.add("Row " + (i + 1) + ": invalid poster_image_url or logo_image_url");
                continue;
            }
            if ((!posterPath.isEmpty() && !isSafeRelativePath(posterPath)) || (!logoPath.isEmpty() && !isSafeRelativePath(logoPath))) {
                rejected++;
                errors.add("Row " + (i + 1) + ": unsafe poster_image_path or logo_image_path");
                continue;
            }

            String dupGroup = computeDuplicateGroupId(title, org, deadline);
            List<ImportedOpportunity> existingGroup = sourceRepository.findByDuplicateGroup(dupGroup);
            boolean isDup = !existingGroup.isEmpty();

            ImportedOpportunity opp = new ImportedOpportunity();
            opp.setSourceId(sourceId);
            opp.setSourceName(source.getName());
            opp.setSourceTrustLevel(source.getTrustLevel());
            opp.setExternalId(getOrDefault(row, "external_id", format + "-" + (i + 1)));
            opp.setTitle(title);
            opp.setOrganization(org);
            opp.setType(type);
            opp.setDescription(getOrDefault(row, "description", "Imported from " + source.getName()));
            opp.setSkills(getOrDefault(row, "skills", "Java"));
            opp.setEligibleBranches(getOrDefault(row, "eligible_branches", "ALL"));
            opp.setMinYear(parseIntOrDefault(row.get("min_year"), 1));
            opp.setMaxYear(parseIntOrDefault(row.get("max_year"), 4));
            opp.setLocation(getOrDefault(row, "location", "Online"));
            String mode = getOrEmpty(row, "mode");
            opp.setRemote(parseBool(row.get("is_remote")) || "remote".equalsIgnoreCase(mode) || "online".equalsIgnoreCase(mode));
            String stipendStr = getOrEmpty(row, "stipend_or_prize");
            opp.setStipendAmount(parseDoubleOrDefault(row.get("stipend_amount"), parseNumericFromText(stipendStr)));
            opp.setFeeAmount(parseDoubleOrDefault(row.get("fee_amount"), parseDoubleOrDefault(row.get("fee"), 0.0)));
            opp.setDeadline(deadline);
            opp.setPostedDate(getOrDefault(row, "posted_date", today));
            opp.setApplicantsCount(parseIntOrDefault(row.get("applicants_count"), 0));
            String srcUrl = getOrDefault(row, "source_url", source.getOfficialUrl());
            opp.setSourceUrl(srcUrl);
            opp.setPosterImageUrl(posterUrl);
            opp.setPosterImagePath(posterPath);
            opp.setLogoImageUrl(logoUrl);
            opp.setLogoImagePath(logoPath);
            opp.setImageTheme(getOrDefault(row, "image_theme", type.toLowerCase(Locale.ROOT)));
            opp.setOrganizationInitials(computeInitials(org));
            opp.setImageAttribution("Source: " + source.getName() + (srcUrl.isEmpty() ? "" : " (" + srcUrl + ")"));
            if (!posterUrl.isEmpty() || !logoUrl.isEmpty() || !posterPath.isEmpty() || !logoPath.isEmpty()) {
                imagesImported++;
            } else {
                imagesMissing++;
            }
            opp.setImportedAt(today);
            opp.setDuplicateGroupId(dupGroup);
            opp.setPrimary(!isDup);
            opp.setAlsoFoundOn(source.getName());

            sourceRepository.insertImportedOpportunity(opp);
            imported++;

            if (isDup) {
                duplicates++;
                reconcileDuplicateGroup(dupGroup);
            }
        }

        ImportBatch batch = new ImportBatch();
        batch.setSourceId(sourceId);
        batch.setSourceName(source.getName());
        batch.setFileName(fileName);
        batch.setFormat(format);
        batch.setTotalRows(total);
        batch.setImportedRows(imported);
        batch.setDuplicateRows(duplicates);
        batch.setRejectedRows(rejected);
        String imgNote = "Images imported: " + imagesImported + ", fallback used: " + imagesMissing;
        batch.setErrorSummary(errors.isEmpty() ? imgNote : imgNote + " | " + String.join(" | ", errors));
        batch.setImportedAt(today);

        sourceRepository.saveImportBatch(batch);
        return batch;
    }

    private void reconcileDuplicateGroup(String dupGroup) {
        List<ImportedOpportunity> group = sourceRepository.findByDuplicateGroup(dupGroup);
        if (group.isEmpty()) return;

        ImportedOpportunity best = group.get(0);
        Set<String> sources = new LinkedHashSet<>();
        for (ImportedOpportunity item : group) {
            sources.add(item.getSourceName());
            if (trustRank(item.getSourceTrustLevel()) > trustRank(best.getSourceTrustLevel())) {
                best = item;
            }
        }
        sourceRepository.updateDuplicateGroupMetadata(dupGroup, best.getId(), String.join(", ", sources));
    }

    /**
     * Pure-Java parser for a JSON array of flat objects: [{"title": "...", ...}, ...]
     */
    public List<Map<String, String>> parseJsonArrayOfObjects(String json) {
        List<Map<String, String>> result = new ArrayList<>();
        if (json == null || json.isBlank()) return result;

        Pattern objPattern = Pattern.compile("\\{([^}]*)\\}", Pattern.DOTALL);
        Pattern kvPattern = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(?:\"([^\"]*)\"|([0-9.\\-]+|true|false|null))");
        Matcher objMatcher = objPattern.matcher(json);

        while (objMatcher.find()) {
            String body = objMatcher.group(1);
            Map<String, String> map = new LinkedHashMap<>();
            Matcher kvMatcher = kvPattern.matcher(body);
            while (kvMatcher.find()) {
                String key = kvMatcher.group(1).trim().toLowerCase(Locale.ROOT);
                String val = kvMatcher.group(2) != null ? kvMatcher.group(2) : kvMatcher.group(3);
                if (val != null && !"null".equals(val)) {
                    map.put(key, val.trim());
                }
            }
            if (!map.isEmpty()) {
                result.add(map);
            }
        }
        return result;
    }

    public void exportSampleTemplates(Path dir) throws IOException {
        Files.createDirectories(dir);
        LocalDate d1 = LocalDate.now().plusDays(6);
        LocalDate d2 = LocalDate.now().plusDays(12);

        String csv = "external_id,title,organization,type,description,skills,deadline,location,mode,stipend_or_prize,fee,source_name,source_url,poster_image_url,logo_image_url,image_theme,eligible_branches,min_year,max_year\n"
                + "EXT-101,AI Campus Innovation Sprint,IIT Patna Incubator,Hackathon,\"Build AI tools for Bihar colleges.\",\"Java, GenAI, React\"," + d1 + ",Patna,Onsite,50000,0,Unstop,https://unstop.com/sample/ai-sprint,,,hackathon,ALL,1,4\n"
                + "EXT-102,Java Backend Summer Intern,Bihar GovTech Cell,Internship,\"6-week Spring Boot & SQL internship.\",\"Java, Spring Boot, SQL\"," + d2 + ",Remote,Remote,12000,0,AICTE Internship,https://internship.aicte-india.org/sample/backend,,,internship,\"CSE,IT\",2,4\n";

        String json = "[\n"
                + "  {\n"
                + "    \"external_id\": \"JSON-201\",\n"
                + "    \"title\": \"AI Campus Innovation Sprint\",\n"
                + "    \"organization\": \"IIT Patna Incubator\",\n"
                + "    \"type\": \"Hackathon\",\n"
                + "    \"description\": \"Build AI tools for Bihar colleges.\",\n"
                + "    \"skills\": \"Java, GenAI, React\",\n"
                + "    \"deadline\": \"" + d1 + "\",\n"
                + "    \"location\": \"Patna\",\n"
                + "    \"mode\": \"Onsite\",\n"
                + "    \"stipend_or_prize\": \"50000\",\n"
                + "    \"fee\": 0,\n"
                + "    \"source_name\": \"Devfolio\",\n"
                + "    \"source_url\": \"https://devfolio.co/sample/ai-sprint\",\n"
                + "    \"poster_image_url\": \"\",\n"
                + "    \"logo_image_url\": \"\",\n"
                + "    \"image_theme\": \"hackathon\",\n"
                + "    \"eligible_branches\": \"ALL\",\n"
                + "    \"min_year\": 1,\n"
                + "    \"max_year\": 4\n"
                + "  }\n"
                + "]\n";

        Files.writeString(dir.resolve("sample_import.csv"), csv, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("sample_import.json"), json, StandardCharsets.UTF_8);
    }

    private boolean isValidIsoDate(String s) {
        if (s == null || s.isBlank()) return false;
        try {
            LocalDate.parse(s.trim().substring(0, 10));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String getOrEmpty(Map<String, String> row, String key) {
        String v = row.get(key);
        return v == null ? "" : v.trim();
    }

    private String getOrDefault(Map<String, String> row, String key, String fallback) {
        String v = row.get(key);
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }

    private int parseIntOrDefault(String s, int fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private double parseDoubleOrDefault(String s, double fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private boolean parseBool(String s) {
        if (s == null) return false;
        String t = s.trim().toLowerCase(Locale.ROOT);
        return "true".equals(t) || "1".equals(t) || "yes".equals(t);
    }

    public boolean isValidHttpUrl(String url) {
        if (url == null || url.isBlank()) return false;
        try {
            java.net.URI uri = java.net.URI.create(url.trim());
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isSafeRelativePath(String path) {
        if (path == null || path.isBlank()) return false;
        String p = path.trim();
        if (p.contains("..") || p.contains("\\") || p.contains(":") || p.startsWith("/")) {
            return false;
        }
        return p.matches("[a-zA-Z0-9._/-]+");
    }

    private double parseNumericFromText(String s) {
        if (s == null || s.isBlank()) return 0.0;
        String digits = s.replaceAll("[^0-9.]", "");
        return parseDoubleOrDefault(digits, 0.0);
    }

    private String computeInitials(String org) {
        if (org == null || org.isBlank()) return "JD";
        String[] parts = org.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.ROOT);
    }
}
