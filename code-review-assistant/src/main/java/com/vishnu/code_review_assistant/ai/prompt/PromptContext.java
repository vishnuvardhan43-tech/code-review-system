package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import lombok.Getter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
public class PromptContext {

    private final Map<String, String> variables;
    private final List<CodeChangeDTO> changes;
    private final List<String> similarPatterns;
    private final List<SemanticChunkDTO> chunks;
    private final int estimatedTokens;

    private PromptContext(Builder builder) {
        this.variables = Map.copyOf(builder.variables);
        this.changes = List.copyOf(builder.changes);
        this.similarPatterns = List.copyOf(builder.similarPatterns);
        this.chunks = List.copyOf(builder.chunks);
        this.estimatedTokens = builder.estimatedTokens;
    }

    public boolean hasSimilarPatterns() {
        return !similarPatterns.isEmpty();
    }

    public boolean hasChanges() {
        return !changes.isEmpty();
    }

    public boolean hasChunks() {
        return !chunks.isEmpty();
    }

    public String getVariable(String key) {
        return variables.getOrDefault(key, "");
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final Map<String, String> variables = new HashMap<>();
        private final List<CodeChangeDTO> changes = new ArrayList<>();
        private final List<String> similarPatterns = new ArrayList<>();
        private final List<SemanticChunkDTO> chunks = new ArrayList<>();
        private int estimatedTokens = 0;

        public Builder variable(String key, String value) {
            if (value != null) {
                variables.put(key, value);
            }
            return this;
        }

        public Builder change(CodeChangeDTO change) {
            if (change != null) {
                changes.add(change);
            }
            return this;
        }

        public Builder changes(List<CodeChangeDTO> changes) {
            if (changes != null) {
                this.changes.addAll(changes);
            }
            return this;
        }

        public Builder similarPattern(String pattern) {
            if (pattern != null) {
                similarPatterns.add(pattern);
            }
            return this;
        }

        public Builder similarPatterns(List<String> patterns) {
            if (patterns != null) {
                this.similarPatterns.addAll(patterns);
            }
            return this;
        }

        public Builder chunk(SemanticChunkDTO chunk) {
            if (chunk != null) {
                chunks.add(chunk);
            }
            return this;
        }

        public Builder chunks(List<SemanticChunkDTO> chunks) {
            if (chunks != null) {
                this.chunks.addAll(chunks);
            }
            return this;
        }

        public Builder estimatedTokens(int estimatedTokens) {
            this.estimatedTokens = estimatedTokens;
            return this;
        }

        public PromptContext build() {
            return new PromptContext(this);
        }
    }
}
