package com.vishnu.code_review_assistant.vector;

import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class RepositoryMemoryService {

    private final ConcurrentHashMap<String, RepositoryMemoryStats> memoryStats = new ConcurrentHashMap<>();

    public List<RetrievalResultDTO> filterByRepository(List<RetrievalResultDTO> results,
                                                        String targetRepository,
                                                        String correlationId) {
        if (results == null || results.isEmpty()) {
            return List.of();
        }

        if (targetRepository == null) {
            return results;
        }

        String targetOrg = targetRepository.contains("/")
                ? targetRepository.split("/")[0] : null;

        List<RetrievalResultDTO> filtered = results.stream()
                .filter(r -> isRelevantRepository(r.getRepository(), targetRepository, targetOrg))
                .toList();

        trackAccess(targetRepository, filtered.size());

        log.debug("[{}] Repository memory filter - Input: {}, Output: {}, Repository: {}",
                correlationId, results.size(), filtered.size(), targetRepository);

        return filtered;
    }

    public List<RetrievalResultDTO> enrichWithRepoContext(List<RetrievalResultDTO> results,
                                                           String repository,
                                                           String correlationId) {
        return results.stream()
                .map(r -> {
                    if (r.getRepository() == null && repository != null) {
                        RetrievalResultDTO enriched = copyWithRepo(r, repository);
                        return enriched;
                    }
                    return r;
                })
                .toList();
    }

    public RepositoryMemoryStats getStats(String repository) {
        return memoryStats.computeIfAbsent(repository, k -> new RepositoryMemoryStats());
    }

    public void recordRetrievalHit(String repository) {
        RepositoryMemoryStats stats = getStats(repository);
        stats.hitCount.incrementAndGet();
        stats.lastAccess.set(System.currentTimeMillis());
    }

    public void recordRetrievalMiss(String repository) {
        RepositoryMemoryStats stats = getStats(repository);
        stats.missCount.incrementAndGet();
        stats.lastAccess.set(System.currentTimeMillis());
    }

    private boolean isRelevantRepository(String resultRepo, String targetRepo, String targetOrg) {
        if (resultRepo == null) return true;

        if (resultRepo.equals(targetRepo)) return true;

        if (targetOrg != null) {
            String resultOrg = resultRepo.contains("/") ? resultRepo.split("/")[0] : null;
            if (targetOrg.equals(resultOrg)) return true;
        }

        return false;
    }

    private RetrievalResultDTO copyWithRepo(RetrievalResultDTO original, String repository) {
        return RetrievalResultDTO.builder()
                .id(original.getId())
                .score(original.getScore())
                .content(original.getContent())
                .repository(repository)
                .prNumber(original.getPrNumber())
                .strategy(original.getStrategy())
                .language(original.getLanguage())
                .timestamp(original.getTimestamp())
                .severityDistribution(original.getSeverityDistribution())
                .build();
    }

    private void trackAccess(String repository, int resultCount) {
        RepositoryMemoryStats stats = getStats(repository);
        stats.accessCount.incrementAndGet();
        stats.lastAccess.set(System.currentTimeMillis());
        if (resultCount > 0) {
            stats.lastHitCount.set(resultCount);
        }
    }

    public static class RepositoryMemoryStats {
        private final AtomicLong accessCount = new AtomicLong(0);
        private final AtomicLong hitCount = new AtomicLong(0);
        private final AtomicLong missCount = new AtomicLong(0);
        private final AtomicLong lastAccess = new AtomicLong(0);
        private final AtomicLong lastHitCount = new AtomicLong(0);

        public long getAccessCount() { return accessCount.get(); }
        public long getHitCount() { return hitCount.get(); }
        public long getMissCount() { return missCount.get(); }
        public long getLastAccess() { return lastAccess.get(); }
        public long getLastHitCount() { return lastHitCount.get(); }

        public double getHitRate() {
            long total = hitCount.get() + missCount.get();
            return total > 0 ? (double) hitCount.get() / total : 0.0;
        }
    }
}
