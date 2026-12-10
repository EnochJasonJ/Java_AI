from datetime import date, timedelta


def get_sample_tasks() -> list[dict[str, str | None]]:
    today = date.today()
    return [
        {
            "id": "TASK-101",
            "title": "Finalize onboarding checklist",
            "status": "IN_PROGRESS",
            "priority": "HIGH",
            "dueDate": (today + timedelta(days=2)).isoformat(),
            "project": "Customer onboarding",
            "blocker": None,
        },
        {
            "id": "TASK-102",
            "title": "Review API error handling",
            "status": "TODO",
            "priority": "URGENT",
            "dueDate": (today + timedelta(days=1)).isoformat(),
            "project": "Platform reliability",
            "blocker": None,
        },
        {
            "id": "TASK-103",
            "title": "Prepare launch metrics dashboard",
            "status": "TODO",
            "priority": "MEDIUM",
            "dueDate": (today + timedelta(days=5)).isoformat(),
            "project": "Product analytics",
            "blocker": None,
        },
        {
            "id": "TASK-104",
            "title": "Approve mobile checkout copy",
            "status": "BLOCKED",
            "priority": "HIGH",
            "dueDate": (today + timedelta(days=3)).isoformat(),
            "project": "Mobile checkout",
            "blocker": "Waiting for final legal review",
        },
        {
            "id": "TASK-105",
            "title": "Write release notes",
            "status": "TODO",
            "priority": "LOW",
            "dueDate": (today + timedelta(days=8)).isoformat(),
            "project": "Release preparation",
            "blocker": None,
        },
    ]
