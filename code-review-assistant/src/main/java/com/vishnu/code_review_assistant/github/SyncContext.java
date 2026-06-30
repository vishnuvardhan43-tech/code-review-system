package com.vishnu.code_review_assistant.github;

import java.util.Set;

public class SyncContext {

    private final String repository;
    private final Integer prNumber;
    private final String oldHeadSha;
    private final String newHeadSha;
    private final String oldBaseSha;
    private final String newBaseSha;
    private final boolean fullReview;
    private final String previousTaskId;
    private final Set<String> changedFiles;

    public SyncContext(String repository, Integer prNumber,
                       String oldHeadSha, String newHeadSha,
                       String oldBaseSha, String newBaseSha,
                       boolean fullReview, String previousTaskId,
                       Set<String> changedFiles) {
        this.repository = repository;
        this.prNumber = prNumber;
        this.oldHeadSha = oldHeadSha;
        this.newHeadSha = newHeadSha;
        this.oldBaseSha = oldBaseSha;
        this.newBaseSha = newBaseSha;
        this.fullReview = fullReview;
        this.previousTaskId = previousTaskId;
        this.changedFiles = changedFiles;
    }

    public static SyncContext fullReview(String repository, Integer prNumber,
                                          String headSha, String baseSha) {
        return new SyncContext(repository, prNumber, null, headSha, null, baseSha,
                true, null, null);
    }

    public static SyncContext incremental(String repository, Integer prNumber,
                                           String oldHeadSha, String newHeadSha,
                                           String oldBaseSha, String newBaseSha,
                                           String previousTaskId, Set<String> changedFiles) {
        return new SyncContext(repository, prNumber, oldHeadSha, newHeadSha,
                oldBaseSha, newBaseSha, false, previousTaskId, changedFiles);
    }

    public String getRepository() { return repository; }
    public Integer getPrNumber() { return prNumber; }
    public String getOldHeadSha() { return oldHeadSha; }
    public String getNewHeadSha() { return newHeadSha; }
    public String getOldBaseSha() { return oldBaseSha; }
    public String getNewBaseSha() { return newBaseSha; }
    public boolean isFullReview() { return fullReview; }
    public String getPreviousTaskId() { return previousTaskId; }
    public Set<String> getChangedFiles() { return changedFiles; }

    public int getChangedFileCount() {
        return changedFiles != null ? changedFiles.size() : 0;
    }

    public boolean hasChanges() {
        return changedFiles != null && !changedFiles.isEmpty();
    }
}
