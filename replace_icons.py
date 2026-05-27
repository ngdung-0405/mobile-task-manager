import os
import glob

replacements = {
    '@android:drawable/arrow_down_float': '@drawable/ic_arrow_down',
    '@android:drawable/ic_menu_search': '@drawable/ic_search',
    '@android:drawable/ic_menu_send': '@drawable/ic_send',
    '@android:drawable/ic_menu_preferences': '@drawable/ic_settings',
    '@android:drawable/ic_popup_reminder': '@drawable/ic_reminder',
    '@android:drawable/ic_menu_save': '@drawable/ic_save',
    '@android:drawable/ic_menu_agenda': '@drawable/ic_board',
    '@android:drawable/ic_input_add': '@drawable/ic_add',
    '@android:drawable/ic_menu_revert': '@drawable/ic_history',
    '@android:drawable/ic_menu_myplaces': '@drawable/ic_workspaces',
    '@android:drawable/sym_def_app_icon': '@drawable/ic_workspaces',
    '@android:drawable/ic_menu_add': '@drawable/ic_add',
    '@android:drawable/ic_menu_close_clear_cancel': '@drawable/ic_close',
    '@android:drawable/checkbox_on_background': '@drawable/ic_check_circle',
    '@android:drawable/ic_dialog_email': '@drawable/ic_email',
    '@android:drawable/ic_menu_edit': '@drawable/ic_edit',
}

def process_file(filepath):
    with open(filepath, 'r', encoding='utf-8') as f:
        content = f.read()

    original = content
    for old_icon, new_icon in replacements.items():
        content = content.replace(old_icon, new_icon)

    if content != original:
        with open(filepath, 'w', encoding='utf-8') as f:
            f.write(content)
        print(f"Updated {filepath}")

res_dir = r'd:\mobile\mobile\app\src\main\res'
for root, _, files in os.walk(res_dir):
    for filename in files:
        if filename.endswith('.xml'):
            process_file(os.path.join(root, filename))

print("Replacement complete.")
