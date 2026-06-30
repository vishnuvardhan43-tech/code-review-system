package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.ai.PromptRouteDTO;
import com.vishnu.code_review_assistant.dto.ai.PromptSelectionResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class PromptRoutingService {

    private final PromptTemplateService promptTemplateService;

    public PromptRoutingService(PromptTemplateService promptTemplateService) {
        this.promptTemplateService = promptTemplateService;
    }

    public PromptRouteDTO buildRoute(PromptSelectionResultDTO selection, String repository) {
        List<String> layers = new ArrayList<>();
        StringBuilder routeBuilder = new StringBuilder();

        String systemPrompt = loadSystemPrompt(selection.getSystemPromptVariant());
        layers.add("system:" + selection.getSystemPromptVariant());
        routeBuilder.append("system:").append(selection.getSystemPromptVariant());

        String languagePrompt = loadLanguagePrompt(selection.getLanguageSpecialization());
        if (languagePrompt != null) {
            layers.add("language:" + selection.getLanguageSpecialization());
            routeBuilder.append(" → lang:").append(selection.getLanguageSpecialization());
        }

        String strategyPrompt = loadStrategyPrompt(selection.getStrategy());
        if (strategyPrompt != null) {
            layers.add("strategy:" + selection.getStrategy().name().toLowerCase());
            routeBuilder.append(" → strategy:").append(selection.getStrategy().name().toLowerCase());
        }

        String repoContext = buildRepositoryContext(repository, selection);
        if (repoContext != null) {
            layers.add("repository:" + repository);
            routeBuilder.append(" → repo:").append(repository);
        }

        layers.add("compression:" + selection.getCompressionLevel().name().toLowerCase());
        routeBuilder.append(" → compression:").append(selection.getCompressionLevel().name().toLowerCase());

        PromptRouteDTO route = PromptRouteDTO.builder()
                .systemPromptVariant(systemPrompt)
                .languageSpecialization(languagePrompt)
                .strategyInstruction(strategyPrompt)
                .repositoryContext(repoContext)
                .composedLayers(layers)
                .totalLayers(layers.size())
                .build();

        log.debug("Prompt route built: {}", route.getLayerSummary());
        return route;
    }

    private String loadSystemPrompt(String variant) {
        String prompt = promptTemplateService.loadTemplate(variant);
        if (prompt == null || prompt.isBlank()) {
            log.warn("System prompt variant '{}' not found, falling back to 'code-review'", variant);
            return promptTemplateService.loadTemplate("code-review");
        }
        return prompt;
    }

    private String loadLanguagePrompt(String specialization) {
        if (specialization == null) return null;
        String prompt = promptTemplateService.loadTemplate(specialization);
        if (prompt == null || prompt.isBlank()) {
            log.debug("Language specialization '{}' not found", specialization);
            return null;
        }
        return prompt;
    }

    private String loadStrategyPrompt(ReviewStrategy strategy) {
        String name = strategy.name().toLowerCase()
                .replace("_focused", "")
                .replace("_review", "");
        String templateName = "strategy-" + name;
        String prompt = promptTemplateService.loadTemplate(templateName);
        if (prompt == null || prompt.isBlank()) {
            return null;
        }
        return prompt;
    }

    private String buildRepositoryContext(String repository, PromptSelectionResultDTO selection) {
        StringBuilder sb = new StringBuilder();
        sb.append("Repository: ").append(repository);
        if (selection.getDetectedLanguage() != null) {
            sb.append("\nPrimary Language: ").append(selection.getDetectedLanguage());
        }
        sb.append("\nReview Strategy: ").append(selection.getStrategy().name().toLowerCase().replace('_', ' '));
        sb.append("\nChunks Analyzed: ").append(selection.getTotalChunks());
        return sb.toString();
    }

    public String composeFinalPrompt(PromptRouteDTO route, PromptSelectionResultDTO selection,
                                      String compressedChanges, String similarPatterns) {
        StringBuilder sb = new StringBuilder();

        sb.append(route.getSystemPromptVariant()).append("\n\n");

        if (route.getLanguageSpecialization() != null) {
            sb.append("## Language Context\n");
            sb.append(route.getLanguageSpecialization()).append("\n\n");
        }

        if (route.getStrategyInstruction() != null) {
            sb.append("## Review Focus\n");
            sb.append(route.getStrategyInstruction()).append("\n\n");
        }

        if (route.getRepositoryContext() != null) {
            sb.append("## Repository Context\n");
            sb.append(route.getRepositoryContext()).append("\n\n");
        }

        if (compressedChanges != null && !compressedChanges.isBlank()) {
            sb.append("## Code Changes\n\n");
            sb.append(compressedChanges).append("\n\n");
        }

        if (similarPatterns != null && !similarPatterns.isBlank()) {
            sb.append("## Similar Issues from Historical Reviews\n");
            sb.append(similarPatterns).append("\n\n");
        }

        sb.append("## Instructions\n");
        sb.append(buildInstructions(selection)).append("\n\n");

        sb.append("## Output Format\n");
        sb.append(buildOutputFormat());

        return sb.toString().strip();
    }

    private String buildInstructions(PromptSelectionResultDTO selection) {
        StringBuilder sb = new StringBuilder();
        sb.append("Review the code changes above and provide structured feedback.\n\n");
        sb.append("Rules:\n");
        sb.append("1. Focus only on the changed lines (added/modified)\n");
        sb.append("2. Do not comment on unchanged code unless directly relevant\n");
        sb.append("3. Each issue must reference the specific file and line number\n");
        sb.append("4. Provide a concrete code suggestion for each issue\n");
        sb.append("5. ");

        if (selection.getStrategy() == ReviewStrategy.QUICK_REVIEW) {
            sb.append("Prioritize critical issues only — skip nitpicks and style suggestions\n");
        } else if (selection.getStrategy() == ReviewStrategy.SECURITY_FOCUSED) {
            sb.append("Prioritize security vulnerabilities above all other concerns\n");
        } else if (selection.getStrategy() == ReviewStrategy.PERFORMANCE_FOCUSED) {
            sb.append("Prioritize performance bottlenecks and resource usage\n");
        } else {
            sb.append("Be concise — prioritize meaningful issues over nitpicks\n");
        }

        return sb.toString();
    }

    private String buildOutputFormat() {
        return """
                Respond with valid JSON only:

                {
                  "summary": "string",
                  "overallScore": number,
                  "strengths": ["string"],
                  "concerns": ["string"],
                  "issues": [
                    {
                      "severity": "critical|major|minor|info",
                      "category": "bug|security|performance|style|best_practice|documentation",
                      "file": "string",
                      "line": number,
                      "message": "string",
                      "suggestion": "string",
                      "confidence": number
                    }
                  ]
                }

                Do not include markdown code fences or any text outside the JSON object.
                """;
    }
}
