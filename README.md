# AI Code Review Assistant

AI-powered tool that automatically reviews GitHub pull requests using locally running LLMs (Ollama). It analyzes code diffs for security, performance, architecture, and code quality — posting structured reviews directly as PR comments on GitHub.

## Features

- Manual PR review trigger via Settings page
- Webhook-based auto-review on new/updated PRs (coming soon)
- Multi-model AI routing (deepseek-coder, codellama) per review capability
- Security audit, performance analysis, architecture evaluation, code quality checks
- Semantic retrieval of similar past reviews via Qdrant vector DB
- Hallucination detection and confidence scoring for AI responses
- Real-time dashboard with review status, analytics, and system health
- GitHub rate-limit handling with automatic retries

## Architecture

```
GitHub PR ──► Webhook/Manual ──► PipelineCoordinator
                                        │
                          ┌─────────────┼─────────────┐
                          ▼             ▼             ▼
                   DiffExtraction  Chunking &    Multi-Model
                                   Ranking       Router
                          │             │             │
                          └─────────────┼─────────────┘
                                        ▼
                              AI Analysis (Ollama)
                                        │
                              ┌─────────┴─────────┐
                              ▼                   ▼
                       Hallucination          Validation
                       Detection             & Scoring
                              │                   │
                              └─────────┬─────────┘
                                        ▼
                              Review Generation
                                        │
                                        ▼
                              Post to GitHub PR
```

## Tech Stack

### Backend
- Java 17, Spring Boot 3.5
- MySQL, JPA / Hibernate
- Maven

### Frontend
- React 19, TypeScript
- Vite, Tailwind CSS
- Recharts, React Query, Zustand

### AI/ML
- Ollama (deepseek-coder:6.7b, codellama:7b, deepseek-coder:1.3b)
- Qdrant vector database for semantic retrieval
- Confidence scoring & hallucination detection pipeline

## Project Structure

```
code-review-assistant/
├── frontend/                          # React dashboard
│   ├── src/
│   │   ├── components/                # Reusable UI components
│   │   ├── features/                  # Feature-specific components
│   │   ├── hooks/                     # Custom React hooks
│   │   ├── layouts/                   # Layout components
│   │   ├── pages/                     # Route pages
│   │   ├── services/                  # API client services
│   │   ├── store/                     # Zustand state
│   │   ├── types/                     # TypeScript types
│   │   └── utils/                     # Utilities
│   ├── index.html
│   ├── package.json
│   ├── vite.config.ts
│   └── tailwind.config.ts
│
├── code-review-assistant/             # Spring Boot backend
│   ├── src/main/java/com/vishnu/code_review_assistant/
│   │   ├── ai/                        # AI orchestration, chunking, routing
│   │   ├── client/                    # GitHub, Ollama, Qdrant clients
│   │   ├── config/                    # Spring config & health indicators
│   │   ├── controller/                # REST controllers
│   │   ├── dto/                       # Data transfer objects
│   │   ├── entity/                    # JPA entities
│   │   ├── exception/                 # Custom exceptions
│   │   ├── github/                    # GitHub event routing & publishing
│   │   ├── repository/               # JPA repositories
│   │   ├── service/                   # Business logic
│   │   └── util/                      # Utilities
│   ├── src/main/resources/
│   │   ├── prompts/                   # AI prompt templates
│   │   ├── static/                    # Built frontend assets
│   │   └── application.yml           # Configuration
│   └── pom.xml
│
├── docker-compose.yml
├── .env.example
└── start-dev.sh
```

## Installation

### Prerequisites
- Java 17+, Maven
- Node.js 18+, npm
- MySQL (or XAMPP)
- Ollama with models: `deepseek-coder:6.7b`, `codellama:7b`, `deepseek-coder:1.3b`
- Qdrant (optional, for semantic retrieval)

### Clone Repository

```bash
git clone https://github.com/vishnuvardhan43-tech/code-review-system.git
cd code-review-system
```

### Backend Setup

```bash
# Configure environment
cp .env.example .env
# Edit .env with your GitHub token and settings

# Build the JAR
cd code-review-assistant
./mvnw clean package -DskipTests

# Run (with MySQL running on localhost:3306)
java -jar target/code-review-assistant-0.0.1-SNAPSHOT.jar \
  --spring.datasource.password= \
  --integration.github.token=YOUR_GITHUB_TOKEN \
  --integration.github.webhook-secret=dev-webhook-secret
```

### Frontend Setup (for development)

```bash
cd frontend
npm install
npm run dev    # Starts on port 3000, proxies /api to backend
```

### Run with Docker

```bash
docker-compose up
```

## Usage

1. Open `http://localhost:8080/api/` in browser
2. Go to **Settings** page
3. Enter a GitHub PR URL (e.g., `https://github.com/owner/repo/pull/123`)
4. Click **Trigger Review**
5. Track progress on the **Reviews** page
6. View detailed analysis on the **Review Detail** page

## Results

The AI review pipeline analyzes each PR for:
- **Security**: Vulnerabilities, hardcoded secrets, injection risks
- **Performance**: Inefficient algorithms, N+1 queries, memory issues
- **Architecture**: Coupling, cohesion, design pattern violations
- **Code Quality**: Style, naming, complexity, duplication
- **Contextual**: References similar past reviews via vector search

## Future Improvements

- Webhook integration for auto-review on GitHub PR events
- User authentication and team workspaces
- Custom prompt templates per repository
- Multi-language support for non-English reviews
- Integration with GitHub Actions CI/CD
- Slack/email notifications on review completion
