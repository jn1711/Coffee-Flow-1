#!/usr/bin/env python3
"""Render the submitted Markdown report as DOCX. Requires python-docx."""
from pathlib import Path
import re
from docx import Document
from docx.shared import Pt, Cm
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

root = Path(__file__).resolve().parents[1]
doc = Document()
section = doc.sections[0]
section.top_margin = section.bottom_margin = Cm(2)
style = doc.styles['Normal']
style.font.name = 'Calibri'
style.font.size = Pt(11)
style.paragraph_format.space_after = Pt(6)
footer = section.footer.paragraphs[0]
footer.alignment = 2
field = OxmlElement('w:fldSimple')
field.set(qn('w:instr'), 'PAGE')
footer._p.append(field)

def clean(text):
    text = re.sub(r'\[([^]]+)\]\(([^)]+)\)', r'\1 (\2)', text)
    return text.replace('**', '').replace('`', '')

sources = ['INTEGRATION_AND_COMPATIBILITY.md', 'ADR-003.md', 'VERIFICATION_REPORT.md']
for index, source in enumerate(sources):
    if index:
        doc.add_page_break()
    lines = (root/'docs'/source).read_text().splitlines()
    i = 0
    in_code = False
    while i < len(lines):
        line = lines[i]
        if line.startswith('```'):
            in_code = not in_code
            if in_code and line == '```mermaid':
                doc.add_paragraph('Mermaid диаграммасының бастапқы коды (көрнекі сызба Markdown нұсқасында):')
            i += 1
            continue
        if in_code:
            run = doc.add_paragraph().add_run(line)
            run.font.name = 'Consolas'
            run.font.size = Pt(8)
        elif line.startswith('|'):
            rows = []
            while i < len(lines) and lines[i].startswith('|'):
                row = [clean(v.strip()) for v in lines[i].strip('|').split('|')]
                if not all(re.fullmatch(r'[:\- ]+', v) for v in row):
                    rows.append(row)
                i += 1
            table = doc.add_table(rows=1, cols=len(rows[0]))
            table.style = 'Table Grid'
            for col, value in enumerate(rows[0]):
                table.rows[0].cells[col].text = value
            for row in rows[1:]:
                cells = table.add_row().cells
                for col, value in enumerate(row[:len(cells)]):
                    cells[col].text = value
            continue
        elif line.startswith('#'):
            level = len(line) - len(line.lstrip('#'))
            doc.add_heading(clean(line[level:].strip()), level=min(level, 3))
        elif line.strip():
            doc.add_paragraph(clean(line))
        i += 1
output = root/'docs'/'Practice_4_Coffee_Flow.docx'
doc.save(output)
print(output)
