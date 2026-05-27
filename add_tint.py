import os
import glob

res_dir = r'd:\mobile\mobile\app\src\main\res\drawable'
for filename in os.listdir(res_dir):
    if filename.startswith('ic_') and filename.endswith('.xml') and filename not in ['ic_launcher_background.xml', 'ic_launcher_foreground.xml', 'ic_back.xml', 'ic_card_comments.xml', 'ic_card_overdue.xml', 'ic_card_priority.xml', 'ic_card_reminders.xml', 'ic_card_today.xml', 'ic_card_upcoming.xml', 'ic_container_bg.xml']:
        filepath = os.path.join(res_dir, filename)
        with open(filepath, 'r', encoding='utf-8') as f:
            content = f.read()
        
        # Add tint if missing and it's a vector we generated (has "#FFFFFF" fillColor)
        if '<vector' in content and 'android:tint' not in content and 'pathData' in content:
            content = content.replace('<vector ', '<vector\n    android:tint="?attr/colorControlNormal"\n    ')
            with open(filepath, 'w', encoding='utf-8') as f:
                f.write(content)
                print(f"Tint added to {filename}")
