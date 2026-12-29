"""Read a current UI hierarchy, retrying transient null roots during window changes."""
import subprocess


def hierarchy():
    for _ in range(3):
        data = subprocess.check_output([
            "adb", "shell",
            'file=/sdcard/dashboard-ui.xml; : > "$file"; '
            'uiautomator dump "$file" >/dev/null && cat "$file"'
        ], text=True).strip()
        if data.startswith("<") and data.endswith("</hierarchy>"):
            return data
    raise AssertionError("Could not read the current Android UI")
