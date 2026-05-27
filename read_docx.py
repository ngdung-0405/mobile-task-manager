import zipfile
import xml.etree.ElementTree as ET
import sys
import os

def extract_text_from_docx(docx_path):
    try:
        with zipfile.ZipFile(docx_path, 'r') as docx:
            xml_content = docx.read('word/document.xml')
            tree = ET.fromstring(xml_content)
            namespaces = {'w': 'http://schemas.openxmlformats.org/wordprocessingml/2006/main'}
            paragraphs = []
            for node in tree.iterfind('.//w:p', namespaces):
                texts = [t.text for t in node.iterfind('.//w:t', namespaces) if t.text]
                if texts:
                    paragraphs.append(''.join(texts))
            return '\n'.join(paragraphs)
    except Exception as e:
        return f"Error: {e}"

if __name__ == "__main__":
    path = r"C:\Users\Admin\Desktop\BẢNG PHÂN CÔNG NHIÊM VỤ Nhóm 4.docx"
    text = extract_text_from_docx(path)
    with open('docx_output.txt', 'w', encoding='utf-8') as f:
        f.write(text)
