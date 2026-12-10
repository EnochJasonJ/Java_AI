import json
import os
import secrets
from typing import List, Optional

import httpx
from dotenv import load_dotenv
from fastapi import FastAPI, Header, HTTPException, status
from google import genai
from google.genai.errors import APIError
from pydantic import BaseModel, Field

from sample_tasks import get_sample_tasks

load_dotenv()

GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-3.8-flash")
GEMINI_SYSTEM_INSTRUCTION = (
    "You are Taskflow AI, a helpful task-management assistant. Give concise, "
    "practical, actionable advice. Each request includes synthetic sample task "
    "records for this demo; they are not the user's real workspace data. Use "
    "those records for task-specific answers, list every record when asked for "
    "all tasks, and never invent tasks, deadlines, statuses, or blockers. If "
    "the user asks for live workspace data, explain that only demo records are "
    "connected."
)
GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
gemini_client = genai.Client(api_key=GEMINI_API_KEY) if GEMINI_API_KEY else None

app = FastAPI(
    title="Task Management GenAI Service",
    version="1.0.0",
    description="Internal task-management assistant with optional Gemini generation.",
)


class PythonRagRequest(BaseModel):
    sessionId: str = Field(min_length=1, max_length=36)
    query: str = Field(min_length=1, max_length=10000)
    userId: int = Field(gt=0)


class CitationDto(BaseModel):
    source: str
    snippet: str


class PythonRagResponse(BaseModel):
    answer: str
    citations: List[CitationDto]
    tokensUsed: int


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/ai/rag", response_model=PythonRagResponse)
def rag(
    request: PythonRagRequest,
    x_internal_key: Optional[str] = Header(default=None, alias="X-Internal-Key"),
):
    expected_secret = os.getenv("GENAI_INTERNAL_SECRET", "")
    if not expected_secret or not x_internal_key or not secrets.compare_digest(x_internal_key, expected_secret):
        raise HTTPException(status_code=403, detail="Invalid or missing internal service key.")

    query = request.query.strip()
    tasks = get_sample_tasks()
    client = gemini_client
    if client is not None:
        return generate_with_gemini(query, tasks, client)
    return generate_mock_response(query, tasks)


def generate_with_gemini(
    query: str,
    tasks: list[dict[str, str | None]],
    client: genai.Client,
) -> PythonRagResponse:
    prompt = (
        f"User question:\n{query}\n\n"
        "Synthetic task records for this demo (JSON):\n"
        f"{json.dumps(tasks, ensure_ascii=False)}"
    )
    try:
        interaction = client.interactions.create(
            model=GEMINI_MODEL,
            input=prompt,
            system_instruction=GEMINI_SYSTEM_INSTRUCTION,
            store=False,
            timeout=40.0,
        )
    except httpx.TimeoutException as exception:
        raise HTTPException(
            status_code=status.HTTP_504_GATEWAY_TIMEOUT,
            detail="Gemini request timed out.",
        ) from exception
    except (APIError, httpx.RequestError) as exception:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail="Gemini API request failed.",
        ) from exception

    answer = (interaction.output_text or "").strip()
    if not answer:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail="Gemini returned an empty response.",
        )

    usage = interaction.usage
    if usage is not None and usage.total_tokens is not None:
        tokens_used = usage.total_tokens
    else:
        tokens_used = max(1, (len(query) + len(answer) + 3) // 4)

    return PythonRagResponse(
        answer=answer,
        citations=build_task_citations(tasks),
        tokensUsed=tokens_used,
    )


def generate_mock_response(
    query: str,
    tasks: list[dict[str, str | None]],
) -> PythonRagResponse:
    lowered_query = query.lower()
    if "task" in lowered_query and any(
        term in lowered_query for term in ("list", "all", "show", "display")
    ):
        task_lines = [
            f"- {task['id']}: {task['title']} ({task['status']}, {task['priority']} priority, "
            f"due {task['dueDate']}, project: {task['project']})"
            for task in tasks
        ]
        answer = "Here are all five synthetic demo tasks:\n" + "\n".join(task_lines)
        citations = build_task_citations(tasks)
    elif any(term in lowered_query for term in ("priorit", "urgent", "what should i do")):
        answer = (
            f"Start with {tasks[1]['id']} ({tasks[1]['title']}), the urgent task due "
            f"{tasks[1]['dueDate']}. Then continue {tasks[0]['id']} and ask Legal to "
            f"resolve the blocker on {tasks[3]['id']}."
        )
        citations = build_task_citations([tasks[1], tasks[0], tasks[3]])
    elif any(term in lowered_query for term in ("deadline", "due date", "due soon")):
        answer = (
            "Upcoming demo deadlines:\n"
            + "\n".join(
                f"- {task['id']}: {task['title']} — due {task['dueDate']}"
                for task in tasks
                if task["id"] != "TASK-105"
            )
        )
        citations = build_task_citations(tasks[:4])
    elif any(term in lowered_query for term in ("block", "blocked", "blocker")):
        answer = (
            f"{tasks[3]['id']} ({tasks[3]['title']}) is blocked: {tasks[3]['blocker']}. "
            f"Follow up with Legal so the task due {tasks[3]['dueDate']} can move forward."
        )
        citations = build_task_citations([tasks[3]])
    else:
        answer = (
            "I can help with the synthetic demo tasks. Ask me to list all tasks, "
            "summarize deadlines, prioritize work, or analyze blockers."
        )
        citations = build_task_citations(tasks)

    tokens_used = max(24, min(320, (len(query.split()) + len(answer.split())) * 2))
    return PythonRagResponse(answer=answer, citations=citations, tokensUsed=tokens_used)


def build_task_citations(tasks: list[dict[str, str | None]]) -> list[CitationDto]:
    citations = []
    for task in tasks:
        snippet = (
            f"{task['title']} — {task['status']}, {task['priority']} priority, "
            f"due {task['dueDate']}; project: {task['project']}."
        )
        if task["blocker"]:
            snippet += f" Blocker: {task['blocker']}."
        citations.append(CitationDto(source=f"sample-tasks/{task['id']}", snippet=snippet))
    return citations
