package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Achievement;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.AchievementRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages Proof Portfolio achievements, student summary, and NAAC/NBA college evidence summary.
 */
public class PortfolioService {

    private final AchievementRepository achievementRepository = new AchievementRepository();

    public List<Achievement> getAchievementsForUser(int userId) {
        return achievementRepository.findByUserId(userId);
    }

    public List<Achievement> getAllAchievements() {
        return achievementRepository.findAll();
    }

    public void addAchievement(Achievement achievement) {
        achievementRepository.addAchievement(achievement);
    }

    public void setVerified(int achievementId, boolean verified) {
        achievementRepository.toggleVerified(achievementId, verified);
    }

    public String generateStudentPortfolioSummary(StudentProfile profile, List<Achievement> achievements) {
        StringBuilder sb = new StringBuilder();
        sb.append("====================================================\n");
        sb.append("JODAAN — VERIFIED STUDENT PROOF PORTFOLIO (DEMO)\n");
        sb.append("====================================================\n");
        if (profile != null) {
            sb.append("Student      : ").append(profile.getUserName()).append("\n");
            sb.append("College      : ").append(profile.getCollegeName()).append("\n");
            sb.append("Branch/Year  : ").append(profile.getBranch()).append(" - Year ").append(profile.getYear()).append("\n");
            sb.append("Career Goal  : ").append(profile.getGoal()).append("\n");
            sb.append("Core Skills  : ").append(String.join(", ", profile.getHaveSkills())).append("\n");
        }
        sb.append("----------------------------------------------------\n");
        long verifiedCount = achievements.stream().filter(Achievement::isVerified).count();
        sb.append("Total Records: ").append(achievements.size())
          .append(" | Verified: ").append(verifiedCount).append("\n\n");

        for (int i = 0; i < achievements.size(); i++) {
            Achievement a = achievements.get(i);
            sb.append(i + 1).append(". [").append(a.isVerified() ? "VERIFIED" : "PENDING").append("] ")
              .append(a.getTitle()).append(" (").append(a.getType()).append(")\n");
            sb.append("   Org: ").append(a.getOrganization())
              .append(" | Date: ").append(a.getAchievementDate()).append("\n");
            if (a.getProofUrl() != null && !a.getProofUrl().isBlank()) {
                sb.append("   Proof: ").append(a.getProofUrl()).append("\n");
            }
        }
        return sb.toString();
    }

    public String generateCollegeEvidenceSummary() {
        List<Achievement> all = achievementRepository.findAll();
        long verified = all.stream().filter(Achievement::isVerified).count();
        long hackathons = all.stream().filter(a -> "Hackathon".equalsIgnoreCase(a.getType())).count();
        long internships = all.stream().filter(a -> "Internship".equalsIgnoreCase(a.getType())).count();
        long workshops = all.stream().filter(a -> "Workshop".equalsIgnoreCase(a.getType())).count();
        long projects = all.stream().filter(a -> "Project".equalsIgnoreCase(a.getType())).count();

        Map<String, Integer> byBranch = new LinkedHashMap<>();
        for (Achievement a : all) {
            String b = a.getBranch() == null ? "Other" : a.getBranch();
            byBranch.put(b, byBranch.getOrDefault(b, 0) + 1);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("====================================================\n");
        sb.append("COLLEGE NAAC / NBA EVIDENCE SUMMARY (JODAAN DEMO)\n");
        sb.append("====================================================\n");
        sb.append("Total Student Achievements : ").append(all.size()).append("\n");
        sb.append("Verified Records           : ").append(verified).append("\n");
        sb.append("Hackathons                 : ").append(hackathons).append("\n");
        sb.append("Internships                : ").append(internships).append("\n");
        sb.append("Workshops                  : ").append(workshops).append("\n");
        sb.append("Projects                   : ").append(projects).append("\n\n");
        sb.append("Branch-wise Participation:\n");
        for (Map.Entry<String, Integer> e : byBranch.entrySet()) {
            sb.append("  - ").append(e.getKey()).append(": ").append(e.getValue()).append(" records\n");
        }
        sb.append("\nNote: Generated from Jodaan SQLite Proof Portfolio demo records.\n");
        return sb.toString();
    }

    public void exportSummaryToFile(Path targetPath, String content) throws IOException {
        Files.writeString(targetPath, content, StandardCharsets.UTF_8);
    }
}
