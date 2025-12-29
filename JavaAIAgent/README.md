# Java AI Agent

A smart AI Agent responsible for answering questions and learning from you or the internet.

## Features
- **Chat**: Talk to the agent naturally.
- **RAG (Retrieval Augmented Generation)**: The agent has a "Memory".
- **Training**: Teach the agent new things using `/train <info>`.
- **Internet Access**: If the agent doesn't know the answer, it searches the web (using DuckDuckGo) and summarizes the results for you.

## Setup
1. **Prerequisites**: Java 17+, Maven.
2. **API Key**: You need an OpenAI API Key OR a Google Gemini API Key (Free tier available at [aistudio.google.com](https://aistudio.google.com/)).

## How to Run
1. Build the project:
   ```bash
   mvn clean package
   ```
2. Run the agent:
   ```bash
   java -jar target/interactive-ai-agent-1.0-SNAPSHOT-jar-with-dependencies.jar
   ```
3. Enter your API Key when prompted.

## Commands
- `/train <text>` : Adds `<text>` to the agent's knowledge base.
- `/exit` : Exits the application.

## customization
The main logic is in `src/main/java/com/example/agent/Main.java`.
You can change the model from `gpt-4o-mini` to others or swap the `WebSearchTool` in `src/main/java/com/example/agent/WebSearchTool.java`.
