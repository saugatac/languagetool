import os
import re
import json
import argparse
import subprocess
import shutil

# --- CACHE SETUP ---
CACHE_FILE = 'regex_fixer_cache.json'
pattern_cache = {}

# --- CONFIGURE THIS PROMPT FOR YOUR LLM ---
# This prompt is crucial for getting good results.
# You might need to adjust it based on how your 'qwq' model best responds.
PROMPT_TEMPLATE = r"""
You are an expert in Java regular expressions and their compatibility with Android. Your task is to convert a regex pattern to be Android-compatible by removing its unsupported embedded flag (like `(?i)` or `(?iu)`) and rewriting the pattern to be case-insensitive using character sets.

For example:
- Input: `(?i)hello`
- Output: `[hH][eE][lL][lL][oO]`

- Input: `(?iu)r$`
- Output: `[rR]$`

- Input: `(?iu)(a)(\d{{1,2}})(ft|in|yd|[kcm]?m)`
- Output: `([aA])(\d{{1,2}})([fF][tT]|[iI][nN]|[yY][dD]|[kKcCmM]?[mM])`

Now, please convert the following pattern. Provide ONLY the corrected regex pattern as the output, with no explanation or extra text.

Pattern: "{pattern}"
"""

# ANSI color codes for better output
class colors:
    RED = '\033[91m'
    GREEN = '\033[92m'
    YELLOW = '\033[93m'
    BLUE = '\033[94m'
    ENDC = '\033[0m'

def load_cache():
    """Loads the cache from a JSON file if it exists."""
    if os.path.exists(CACHE_FILE):
        with open(CACHE_FILE, 'r', encoding='utf-8') as f:
            try:
                global pattern_cache
                pattern_cache = json.load(f)
                print(f"✅ Loaded {len(pattern_cache)} items from cache file.")
            except json.JSONDecodeError:
                print(f"{colors.RED}Warning: Could not decode cache file. Starting fresh.{colors.ENDC}")

def save_cache():
    """Saves the cache to a JSON file."""
    with open(CACHE_FILE, 'w', encoding='utf-8') as f:
        json.dump(pattern_cache, f, indent=2, ensure_ascii=False)
    print(f"\n✅ Saved {len(pattern_cache)} items to cache file: {CACHE_FILE}")

def hide_think_block(llm_output):
    """Removes <think>...</think> blocks from the LLM's output string."""
    pattern = re.compile(r"<think>.*?</think>", re.DOTALL)
    return pattern.sub("", llm_output).strip()

def get_llm_suggestion(pattern_to_fix):
    """Calls the local Ollama LLM to get a suggested replacement, using a cache."""
    # --- CACHE LOGIC ---
    if pattern_to_fix in pattern_cache:
        print(f"{colors.BLUE}  -> Suggestion from cache.{colors.ENDC}")
        return pattern_cache[pattern_to_fix]

    prompt = PROMPT_TEMPLATE.format(pattern=pattern_to_fix)
    print("  -> Querying local LLM for a fix...")
    try:
        # NOTE: Adjust 'qwq' if you use a different model name in Ollama
        result = subprocess.run(
            ['ollama', 'run', 'qwq', prompt],
            capture_output=True,
            text=True,
            timeout=180  # 180-second timeout
        )
        if result.returncode == 0:
            suggestion = hide_think_block(result.stdout)
            # Update cache with the new suggestion
            pattern_cache[pattern_to_fix] = suggestion
            return suggestion
        else:
            return f"Error from Ollama: {result.stderr.strip()}"
    except FileNotFoundError:
        return "Error: 'ollama' command not found. Is Ollama installed and in your PATH?"
    except Exception as e:
        return f"An error occurred: {e}"

def _collect_target_files(path: str):
    """Return a list of files to process. Accepts a directory or a single file path."""
    if os.path.isfile(path):
        return [path]
    files = []
    for root, _, filenames in os.walk(path):
        for filename in filenames:
            if filename.endswith((".xml", ".txt")):
                files.append(os.path.join(root, filename))
    return files

def find_and_suggest_fixes(path: str, apply_changes: bool = False, backup: bool = True):
    """Find problematic regex patterns, suggest fixes, and optionally apply them in-place.

    When apply_changes is True, the source file(s) will be modified directly, with an optional backup copy.
    """
    # This regex finds attributes like regexp="..." or regexp_match="..."
    # and captures the flag and the pattern.
    attribute_pattern = re.compile(r'(regexp(?:_match)?=")(\(\?[iu-]+\))([^"]*)(")')

    target = os.path.abspath(path)
    print(f"🔍 Starting scan in: {target}\n")

    files = _collect_target_files(path)
    total_files_changed = 0
    total_replacements = 0

    for file_path in files:
        try:
            with open(file_path, 'r', encoding='utf-8') as f:
                content = f.read()

            matches = list(attribute_pattern.finditer(content))
            if not matches:
                continue

            print(f"--- Reviewing issues in: {file_path} ---")

            new_content_parts = []
            last_index = 0
            file_replacements = 0

            for match in matches:
                full_match_text = match.group(0)
                flag = match.group(2)
                pattern = match.group(3)
                original_pattern_with_flag = flag + pattern

                print(f"\n{colors.YELLOW}Found pattern:{colors.ENDC} {original_pattern_with_flag}")

                suggestion = get_llm_suggestion(original_pattern_with_flag)

                # If an error was returned by the LLM call, keep original
                if suggestion.startswith("Error:") or suggestion.startswith("Error from Ollama:") or not suggestion:
                    print(f"{colors.RED}! Skipping due to suggestion error:{colors.ENDC} {suggestion}")
                    # Keep the original text
                    new_content_parts.append(content[last_index:match.end()])
                    last_index = match.end()
                    continue

                print(f"{colors.RED}- Original:  {full_match_text}{colors.ENDC}")
                suggested_attribute = match.group(1) + suggestion + match.group(4)
                print(f"{colors.GREEN}+ Suggested: {suggested_attribute}{colors.ENDC}")

                # Build new content
                new_content_parts.append(content[last_index:match.start()])
                new_content_parts.append(suggested_attribute)
                last_index = match.end()
                file_replacements += 1

            # Append the tail of the file
            new_content_parts.append(content[last_index:])
            new_content = ''.join(new_content_parts)

            if apply_changes and file_replacements > 0 and new_content != content:
                if backup:
                    backup_path = file_path + ".bak"
                    # Don't overwrite an existing backup unintentionally
                    if not os.path.exists(backup_path):
                        shutil.copyfile(file_path, backup_path)
                        print(f"🗂  Backup created: {backup_path}")
                    else:
                        print(f"🗂  Backup exists, not overwritten: {backup_path}")
                with open(file_path, 'w', encoding='utf-8') as f:
                    f.write(new_content)
                print(f"✍️  Applied {file_replacements} replacement(s) to {file_path}")
                total_files_changed += 1
                total_replacements += file_replacements
            else:
                if file_replacements:
                    print(f"🔎 Dry-run: {file_replacements} replacement(s) suggested for {file_path}")

            print("-" * (len(file_path) + 23) + "\n")

        except (IOError, UnicodeDecodeError) as e:
            print(f"Could not read file {file_path}: {e}")

    if apply_changes:
        print(f"✅ Apply complete. Files changed: {total_files_changed}, total replacements: {total_replacements}")
    else:
        print("✅ Scan complete (dry-run). Use --apply to write changes.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Find and fix LanguageTool regex patterns (Android-compatible) using a local LLM."
    )
    parser.add_argument(
        "path",
        help="Path to scan: a directory or a single file (e.g., grammar.xml)."
    )
    parser.add_argument(
        "--apply",
        action="store_true",
        help="Apply fixes in-place instead of dry-run."
    )
    parser.add_argument(
        "--no-backup",
        action="store_true",
        help="Do not create a .bak backup when applying changes."
    )
    args = parser.parse_args()

    if not os.path.exists(args.path):
        print(f"Error: Path not found at '{args.path}'")
    else:
        load_cache()
        try:
            find_and_suggest_fixes(args.path, apply_changes=args.apply, backup=not args.no_backup)
        finally:
            save_cache()