package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class PromptTemplateService {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{\\s*(\\w+)\\s*}}");
    private static final Pattern CONDITIONAL_PATTERN = Pattern.compile(
            "\\{\\{#if\\s+(\\w+)}}(.*?)\\{\\/if}}", Pattern.DOTALL);

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    @PostConstruct
    public void init() {
        loadTemplates("classpath:prompts/system/*.md");
        loadTemplates("classpath:prompts/templates/*.md");
        loadTemplates("classpath:prompts/strategies/*.md");
        loadTemplates("classpath:prompts/language/*.md");
        log.info("Prompt templates loaded: {} (system={}, templates={}, strategies={}, language={})",
                templateCache.size(),
                countByPrefix("code-review"), countByPrefix("full"),
                countByPrefix("strategy"), countByPrefix("lang"));
    }

    private long countByPrefix(String prefix) {
        return templateCache.keySet().stream().filter(k -> k.startsWith(prefix)).count();
    }

    private void loadTemplates(String pattern) {
        try {
            Resource[] resources = resourceResolver.getResources(pattern);
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                if (filename != null) {
                    String name = filename.replace(".md", "");
                    String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                    templateCache.put(name, content);
                    log.debug("Loaded prompt template: {}", name);
                }
            }
        } catch (IOException e) {
            log.warn("Failed to load templates matching: {}", pattern, e);
        }
    }

    public String loadTemplate(String name) {
        String template = templateCache.get(name);
        if (template == null) {
            log.warn("Prompt template not found: {}", name);
            return "";
        }
        return template;
    }

    public String renderFullReview(PromptContext context) {
        long startTime = System.currentTimeMillis();

        String template = loadTemplate("full-review");
        String systemPrompt = loadTemplate("system/code-review");

        String rendered = template.replace("{{systemPrompt}}", systemPrompt);

        rendered = replaceVariables(rendered, context.getVariables());
        rendered = processConditionals(rendered, context);

        if (context.hasChunks()) {
            rendered = rendered.replace("{{changes}}", buildChunksSection(context));
        } else {
            rendered = rendered.replace("{{changes}}", buildChangesSection(context));
        }

        rendered = rendered.replace("{{similarPatterns}}", buildSimilarPatternsSection(context));

        String clean = rendered.replaceAll("(?m)^[ \t]*\n", "\n").strip();

        log.info("Review prompt rendered - Template: full-review, Chunks: {}, EstimatedTokens: {}, RenderTime: {}ms",
                context.getChunks().size(), context.getEstimatedTokens(), System.currentTimeMillis() - startTime);

        return clean;
    }

    private String replaceVariables(String template, Map<String, String> variables) {
        StringBuffer result = new StringBuffer();
        Matcher matcher = VARIABLE_PATTERN.matcher(template);
        while (matcher.find()) {
            String varName = matcher.group(1);
            String value = variables.getOrDefault(varName, "");
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String processConditionals(String template, PromptContext context) {
        StringBuffer result = new StringBuffer();
        Matcher matcher = CONDITIONAL_PATTERN.matcher(template);
        while (matcher.find()) {
            String varName = matcher.group(1);
            String blockContent = matcher.group(2);

            boolean include = switch (varName) {
                case "hasSimilarPatterns" -> context.hasSimilarPatterns();
                case "hasChanges" -> context.hasChanges();
                case "hasChunks" -> context.hasChunks();
                default -> false;
            };

            matcher.appendReplacement(result, Matcher.quoteReplacement(include ? blockContent : ""));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String buildChangesSection(PromptContext context) {
        if (!context.hasChanges()) {
            return "(no changes provided)";
        }

        StringBuilder sb = new StringBuilder();
        for (CodeChangeDTO change : context.getChanges()) {
            sb.append("### File: ").append(change.getFilePath()).append("\n");
            sb.append("Status: ").append(change.getStatus()).append("\n");
            if (change.getAdditions() != null) {
                sb.append("Additions: +").append(change.getAdditions());
            }
            if (change.getDeletions() != null) {
                sb.append(", Deletions: -").append(change.getDeletions());
            }
            sb.append("\n\n");

            if (change.getDiffContent() != null && !change.getDiffContent().isEmpty()) {
                sb.append("```diff\n").append(change.getDiffContent()).append("\n```\n\n");
            }

            if (change.getLineChanges() != null && !change.getLineChanges().isEmpty()) {
                for (CodeChangeDTO.LineChangeDTO line : change.getLineChanges()) {
                    String prefix = switch (line.getChangeType()) {
                        case "added" -> "+ ";
                        case "removed" -> "- ";
                        default -> "  ";
                    };
                    sb.append(prefix);
                    if (line.getNewLineNumber() != null) {
                        sb.append("L").append(line.getNewLineNumber()).append(": ");
                    }
                    sb.append(line.getContent()).append("\n");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    public String buildChunksSection(PromptContext context) {
        if (!context.hasChunks()) {
            return buildChangesSection(context);
        }

        StringBuilder sb = new StringBuilder();
        List<SemanticChunkDTO> chunks = context.getChunks();

        for (int i = 0; i < chunks.size(); i++) {
            SemanticChunkDTO chunk = chunks.get(i);
            sb.append("### Chunk ").append(i + 1).append(": ").append(chunk.getFilePath()).append("\n");
            sb.append("Type: ").append(chunk.getChunkType()).append("\n");
            sb.append("Lines: ").append(chunk.getStartLine()).append("-").append(chunk.getEndLine()).append("\n");
            sb.append("Language: ").append(chunk.getLanguage()).append("\n\n");

            sb.append("```").append(chunk.getLanguage().toLowerCase()).append("\n");
            sb.append(chunk.getContent()).append("\n```\n\n");
        }

        return sb.toString();
    }

    private String buildSimilarPatternsSection(PromptContext context) {
        if (!context.hasSimilarPatterns()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < context.getSimilarPatterns().size(); i++) {
            sb.append(i + 1).append(". ").append(context.getSimilarPatterns().get(i)).append("\n");
        }
        return sb.toString();
    }
}
