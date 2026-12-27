import re,sys
from pathlib import Path
p=Path(sys.argv[1]).read_text()
m=Path(sys.argv[2]).read_text()
allowed={"android.permission.ACCESS_NETWORK_STATE","android.permission.QUERY_ALL_PACKAGES"}
actual=set(re.findall(r"uses-permission: name='([^']+)'",p))
if actual != allowed: raise SystemExit(f"Unexpected permission set: {actual}")
for marker in ["E: service", "E: receiver", "E: provider", "android.permission.BIND_DEVICE_ADMIN"]:
    if marker in m: raise SystemExit(f"Unexpected component: {marker}")
if len(re.findall(r"E: activity\s",m)) != 1: raise SystemExit("Expected one activity")
print("Monitor-only manifest checks passed")
