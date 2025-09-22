import os
import argparse
import xml.etree.ElementTree as ET

def remove_problematic_antipatterns(file_path):
    """
    Parses an XML file and removes antipatterns with specific complex structures
    that are known to cause crashes on Android.
    """
    try:
        tree = ET.parse(file_path)
        root = tree.getroot()
        
        nodes_to_remove = []
        
        # Find all <antipattern> elements in the document
        for antipattern in root.findall('.//antipattern'):
            tokens = antipattern.findall('token')
            
            # --- Check for Structure A: Three tokens with two <match no="0"/> ---
            if len(tokens) == 3:
                second_token_match = tokens[1].find('match')
                third_token_match = tokens[2].find('match')
                if (second_token_match is not None and second_token_match.get('no') == '0' and
                    third_token_match is not None and third_token_match.get('no') == '0'):
                    nodes_to_remove.append(antipattern)
                    continue # Move to the next antipattern

            # --- Check for Structure B: Two tokens, first is regex list, second is <match no="0"/> ---
            if len(tokens) == 2:
                first_token = tokens[0]
                second_token = tokens[1]
                second_token_match = second_token.find('match')

                if (first_token.get('regexp') == 'yes' and
                    second_token_match is not None and second_token_match.get('no') == '0'):
                    # Check if the regex is a simple alternation list
                    if '|' in first_token.text:
                         nodes_to_remove.append(antipattern)

        if not nodes_to_remove:
            return False

        # To safely remove nodes, we need to find their parents first
        parent_map = {c: p for p in root.iter() for c in p}
        for node in nodes_to_remove:
            parent = parent_map.get(node)
            if parent is not None:
                parent.remove(node)
        
        print(f"   -> Removed {len(nodes_to_remove)} complex antipattern(s) from: {os.path.basename(file_path)}")
        
        # Write the modified tree back to the file
        tree.write(file_path, encoding='utf-8', xml_declaration=True)
        return True

    except ET.ParseError as e:
        print(f"Could not parse XML file {file_path}: {e}")
        return False
    except Exception as e:
        print(f"An error occurred while processing {file_path}: {e}")
        return False


def process_directory(directory):
    """Recursively finds and processes all grammar and style XML files."""
    print(f"🔍 Starting scan to remove complex antipatterns in: {os.path.abspath(directory)}\n")
    files_modified_count = 0

    for root, _, files in os.walk(directory):
        for filename in files:
            if filename.endswith(("grammar.xml", "style.xml")):
                file_path = os.path.join(root, filename)
                if remove_problematic_antipatterns(file_path):
                    files_modified_count += 1
    
    print(f"\n✅ Scan complete. Modified {files_modified_count} file(s).")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(
        description="Automatically remove specific complex antipatterns from LanguageTool rule files."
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