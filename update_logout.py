import os

logout_path = 'M17,17.25V14H10V10H17V6.75L22.25,12L17,17.25M13,2A2,2 0 0,1 15,4V8H13V4H4V20H13V16H15V20A2,2 0 0,1 13,22H4A2,2 0 0,1 2,20V4A2,2 0 0,1 4,2H13Z'

content = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:tint="?attr/colorControlNormal"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFF"
        android:pathData="{logout_path}" />
</vector>
"""

with open(r'd:\mobile\mobile\app\src\main\res\drawable\ic_logout.xml', 'w', encoding='utf-8') as f:
    f.write(content)

# Update menu_main.xml
menu_path = r'd:\mobile\mobile\app\src\main\res\menu\menu_main.xml'
with open(menu_path, 'r', encoding='utf-8') as f:
    menu_content = f.read()
menu_content = menu_content.replace('@android:drawable/ic_lock_power_off', '@drawable/ic_logout')
with open(menu_path, 'w', encoding='utf-8') as f:
    f.write(menu_content)

print("Logout icon updated.")
