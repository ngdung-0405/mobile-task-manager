import os
import textwrap

drawable_paths = {
    'ic_home.xml': 'M12,3L20,9V21H15V14H9V21H4V9L12,3M12,5.69L6,10.19V19H7V12H17V19H18V10.19L12,5.69Z',
    'ic_bell.xml': 'M12,2A2,2 0 0,1 14,4V4.29C16.89,5.15 19,7.86 19,11V16L21,18V19H3V18L5,16V11C5,7.86 7.11,5.15 10,4.29V4A2,2 0 0,1 12,2M14,20A2,2 0 0,1 12,22A2,2 0 0,1 10,20H14Z',
    'ic_folder.xml': 'M10,4L12,6H20A2,2 0 0,1 22,8V18A2,2 0 0,1 20,20H4C2.89,20 2,19.1 2,18V6C2,4.89 2.89,4 4,4H10M4,8V18H20V8H4Z',
}

base_dir = r'd:\mobile\mobile\app\src\main\res\drawable'
for name, path in drawable_paths.items():
    content = textwrap.dedent(f"""\
    <?xml version="1.0" encoding="utf-8"?>
    <vector xmlns:android="http://schemas.android.com/apk/res/android"
        android:tint="?attr/colorControlNormal"
        android:width="24dp"
        android:height="24dp"
        android:viewportWidth="24"
        android:viewportHeight="24">
        <path
            android:fillColor="#FFFFFF"
            android:pathData="{path}" />
    </vector>
    """)
    with open(os.path.join(base_dir, name), 'w', encoding='utf-8') as f:
        f.write(content)

# Update menu_bottom_nav.xml
menu_path = r'd:\mobile\mobile\app\src\main\res\menu\menu_bottom_nav.xml'
with open(menu_path, 'r', encoding='utf-8') as f:
    menu_content = f.read()

menu_content = menu_content.replace('@android:drawable/ic_menu_view', '@drawable/ic_home')
menu_content = menu_content.replace('@drawable/ic_reminder', '@drawable/ic_bell')
menu_content = menu_content.replace('@android:drawable/ic_menu_sort_by_size', '@drawable/ic_folder')

with open(menu_path, 'w', encoding='utf-8') as f:
    f.write(menu_content)

print("Nav icons created and updated.")
