import os
import argparse
import xml.etree.ElementTree as ET

def master_cleanup(file_path):
    """
    Parses an XML file and removes all known problematic antipattern structures
    that cause crashes on Android.
    """
    try:
        tree = ET.parse(file_path)
        root = tree.getroot()
        
        nodes_to_remove = []
        
        for antipattern in root.findall('.//antipattern'):
            tokens = antipattern.findall('token')
            
            # --- Problem Type 1: The simple two-token back-reference ---
            if len(tokens) == 2:
                second_token = tokens[1]
                match_tag = second_token.find('match')
                if match_tag is not None and match_tag.get('no') == '0':
                    nodes_to_remove.append(antipattern)
                    continue

            # --- Problem Type 2: The three-token inflection chain ---
            if len(tokens) == 3:
                second_token_match = tokens[1].find('match')
                third_token_match = tokens[2].find('match')
                if (second_token_match is not None and second_token_match.get('no') == '0' and
                    third_token_match is not None and third_token_match.get('no') == '0'):
                    nodes_to_remove.append(antipattern)
                    continue

            # --- Problem Type 3: The regex list + back-reference ---
            if len(tokens) == 2:
                first_token = tokens[0]
                second_token = tokens[1]
                second_token_match = second_token.find('match')
                if (first_token.get('regexp') == 'yes' and
                    second_token_match is not None and second_token_match.get('no') == '0'):
                    if first_token.text and '|' in first_token.text:
                         nodes_to_remove.append(antipattern)

        if not nodes_to_remove:
            return False

        parent_map = {c: p for p in root.iter() for c in p}
        for node in nodes_to_remove:
            parent = parent_map.get(node)
            if parent is not None:
                parent.remove(node)
        
        print(f"   -> Removed {len(nodes_to_remove)} problematic antipattern(s) from: {os.path.basename(file_path)}")
        
        tree.write(file_path, encoding='utf-8', xml_declaration=True)
        return True

    except Exception as e:
        print(f"An error occurred while processing {file_path}: {e}")
        return False

def process_directory(directory):
    """Recursively finds and processes all grammar and style XML files."""
    print(f"🔍 Starting master cleanup scan in: {os.path.abspath(directory)}\n")
    files_modified_count = 0
    for root, _, files in os.walk(directory):
        for filename in files:
            if filename.endswith(("grammar.xml", "style.xml")):
                file_path = os.path.join(root, filename)
                if master_cleanup(file_path):
                    files_modified_count += 1
    
    print(f"\n✅ Scan complete. Modified {files_modified_count} file(s).")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Consolidated script to remove all known problematic antipatterns.")
    parser.add_argument("directory", help="The path to the LanguageTool project directory to scan.")
    args = parser.parse_args()
    
    if not os.path.isdir(args.directory):
        print(f"Error: Directory not found at '{args.directory}'")
    else:
        process_directory(args.directory)