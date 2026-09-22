#!/usr/bin/env python3
"""Create the folder structure for the SMS callback service project."""

from __future__ import annotations

import argparse
from pathlib import Path


def create_project_structure(base_dir: Path) -> None:
    folders = [
        "src/main/java/com/tcs/sms/callbackservice/config",
        "src/main/java/com/tcs/sms/callbackservice/constants",
        "src/main/java/com/tcs/sms/callbackservice/controller",
        "src/main/java/com/tcs/sms/callbackservice/dto",
        "src/main/java/com/tcs/sms/callbackservice/exception",
        "src/main/java/com/tcs/sms/callbackservice/filter",
        "src/main/java/com/tcs/sms/callbackservice/interceptor",
        "src/main/java/com/tcs/sms/callbackservice/model",
        "src/main/java/com/tcs/sms/callbackservice/repository",
        "src/main/java/com/tcs/sms/callbackservice/service",
        "src/main/java/com/tcs/sms/callbackservice/util",
        "src/main/java/com/tcs/sms/callbackservice/validation",
        "src/main/resources",
        "src/test/java/com/tcs/sms/callbackservice/dto",
        "logs",
        "doc",
        ".vscode",
    ]

    for folder in folders:
        (base_dir / folder).mkdir(parents=True, exist_ok=True)

    print(f"Created project folders under: {base_dir}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Create the SMS callback service folder structure.")
    parser.add_argument(
        "--base-dir",
        type=Path,
        default=Path.cwd(),
        help="Root directory where the project folders should be created.",
    )
    args = parser.parse_args()
    create_project_structure(args.base_dir)
