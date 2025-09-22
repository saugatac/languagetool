import os
import re
import argparse

def fix_back_references_in_file(file_path):
    # CORRECTED: Added 'r' to make this a raw string and fix the SyntaxError
    r"""
    Finds and fixes \N style back-references within the content of
    <suggestion> and <message> tags in a single XML file.
    """
    try:
        with open(file_path, 'r', encoding='utf-8') as f:
            original_content = f.read()
    except (IOError, UnicodeDecodeError) as e:
        print(f"Could not read file {file_path}: {e}")
        return False

    def replacer_func(match):
        """
        This function is called for each <suggestion> or <message> block found.
        It fixes the content inside the tag and returns the corrected full block.
        """
        opening_tag = match.group(1)
        inner_content = match.group(2)
        closing_tag = match.group(3)

        # Perform simple text replacement on the isolated inner content.
        # Loop from 9 down to 1 to avoid replacing '\1' inside '\10'.
        for i in range(9, 0, -1):
            placeholder = f'\\{i}'
            replacement = f'<match no="{i}"/>'
            inner_content = inner_content.replace(placeholder, replacement)
        
        # Return the reconstructed full tag
        return opening_tag + inner_content + closing_tag

    # This regex finds the tags and their content.
    tag_pattern = re.compile(
        r"(<(?:suggestion|message)[^>]*?>)(.*?)(</(?:suggestion|message)>)",
        re.DOTALL
    )

    # Use re.sub with our replacer function to perform the safe replacement.
    modified_content = tag_pattern.sub(replacer_func, original_content)

    if original_content != modified_content:
        print(f"   -> Found and fixed issues in: {os.path.basename(file_path)}")
        try:
            with open(file_path, 'w', encoding='utf-8') as f:
                f.write(modified_content)
            return True
        except IOError as e:
            print(f"Could not write to file {file_path}: {e}")
            return False
    
    return False


def process_directory(directory):
    """Recursively finds and processes all grammar and style XML files."""
    print(f"🔍 Starting scan and fix in: {os.path.abspath(directory)}\n")
    files_modified_count = 0

    for root, _, files in os.walk(directory):
        for filename in files:
            if filename.endswith(("grammar.xml", "style.xml")):
                file_path = os.path.join(root, filename)
                if fix_back_references_in_file(file_path):
                    files_modified_count += 1
    
    print(f"\n✅ Scan complete. Modified {files_modified_count} file(s).")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Automatically fix \\N style back-references in LanguageTool rule files."
    )
    parser.add_argument(
        "directory",
        help="The path to the LanguageTool project directory to scan."
    )
    args = parser.parse_args()
    
    if not os.path.isdir(args.directory):
        print(f"Error: Directory not found at '{args.directory}'")
    else:
        process_directory(args.directory)