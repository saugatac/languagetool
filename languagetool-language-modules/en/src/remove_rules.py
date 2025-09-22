import os
import argparse
import xml.etree.ElementTree as ET

def remove_problematic_antipatterns(file_path):
    """
    Parses an XML file and removes any <antipattern> that contains
    a second <token> with a <match no="0"/>.
    """
    try:
        # We need to register the namespace to properly handle DTD entities
        # although we are not using them for finding/removing.
        # This helps in preserving the original DOCTYPE.
        tree = ET.parse(file_path)
        root = tree.getroot()
        
        parents_to_clean = []
        
        # Find all <antipattern> elements in the document
        for antipattern in root.findall('.//antipattern'):
            tokens = antipattern.findall('token')
            
            # Check if the structure matches our problematic pattern
            if len(tokens) == 2:
                second_token = tokens[1]
                match_tag = second_token.find('match')
                if match_tag is not None and match_tag.get('no') == '0':
                    # This is a problematic antipattern. We need to find its parent to remove it.
                    # The findall('.//') finds all descendants, so we need to find the direct parent.
                    parent_map = {c: p for p in root.iter() for c in p}
                    parent = parent_map.get(antipattern)
                    if parent is not None:
                        parents_to_clean.append((parent, antipattern))

        if not parents_to_clean:
            return False # No changes made

        # Remove the identified nodes from their parents
        for parent, child_to_remove in parents_to_clean:
            parent.remove(child_to_remove)
            
        print(f"   -> Found and removed problematic antipattern(s) in: {os.path.basename(file_path)}")
        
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
    print(f"🔍 Starting scan to remove antipatterns in: {os.path.abspath(directory)}\n")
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
        description="Automatically remove specific problematic <antipattern> tags from LanguageTool rule files."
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