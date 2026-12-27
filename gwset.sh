#!/system/bin/sh
# gwset.sh static <ip> <prefix> <gateway> <dns1> [dns2]
# gwset.sh dhcp
# Rewrites the IpConfiguration block of /data/misc/wifi/WifiConfigStore.xml.
# Run as root (via su). Takes effect after a reboot.
MODE="$1"

F=/data/misc/wifi/WifiConfigStore.xml
[ -f "$F" ] || { echo "NO CONFIG FILE"; exit 1; }

cp -f "$F" /data/local/tmp/WifiConfigStore.xml.bak 2>/dev/null
chmod 644 /data/local/tmp/WifiConfigStore.xml.bak 2>/dev/null

TMP=/data/local/tmp/wcs.gw.tmp

if [ "$MODE" = "dhcp" ]; then
  awk '
  BEGIN { inb = 0 }
  /<IpConfiguration>/ {
      print "<IpConfiguration>"
      print "<string name=\"IpAssignment\">DHCP</string>"
      print "<string name=\"ProxySettings\">NONE</string>"
      print "</IpConfiguration>"
      inb = 1
      next
  }
  inb == 1 {
      if ($0 ~ /<\/IpConfiguration>/) inb = 0
      next
  }
  { print }
  ' "$F" > "$TMP" || { echo "AWK FAILED"; exit 1; }
  grep -q '<string name="IpAssignment">DHCP</string>' "$TMP" || { echo "VERIFY FAILED"; exit 1; }
  cp -f "$TMP" "$F"
  chown system:system "$F"
  chmod 600 "$F"
  rm -f "$TMP"
  echo "OK: DHCP (reboot to apply)"
  exit 0
fi

if [ "$MODE" != "static" ]; then
  echo "usage: gwset.sh static <ip> <pfx> <gw> <dns> | gwset.sh dhcp"
  exit 1
fi

IP="$2"; PFX="$3"; GW="$4"; D1="$5"; D2="$6"

case "$IP" in
  *.*.*.*) ;;
  *) echo "BAD IP: $IP"; exit 1 ;;
esac
case "$GW" in
  *.*.*.*) ;;
  *) echo "BAD GW: $GW"; exit 1 ;;
esac
case "$D1" in
  *.*.*.*) ;;
  *) echo "BAD DNS: $D1"; exit 1 ;;
esac
case "$PFX" in
  ''|*[!0-9]*) echo "BAD PREFIX: $PFX"; exit 1 ;;
esac

awk -v ip="$IP" -v pfx="$PFX" -v gw="$GW" -v d1="$D1" -v d2="$D2" '
BEGIN { inb = 0 }
/<IpConfiguration>/ {
    print "<IpConfiguration>"
    print "<string name=\"IpAssignment\">STATIC</string>"
    print "<string name=\"LinkAddress\">" ip "</string>"
    print "<int name=\"LinkPrefixLength\" value=\"" pfx "\" />"
    print "<string name=\"GatewayAddress\">" gw "</string>"
    if (d2 != "") {
        print "<string-array name=\"DNSServers\" num=\"2\">"
        print "<item value=\"" d1 "\" />"
        print "<item value=\"" d2 "\" />"
        print "</string-array>"
    } else {
        print "<string-array name=\"DNSServers\" num=\"1\">"
        print "<item value=\"" d1 "\" />"
        print "</string-array>"
    }
    print "<string name=\"ProxySettings\">NONE</string>"
    print "</IpConfiguration>"
    inb = 1
    next
}
inb == 1 {
    if ($0 ~ /<\/IpConfiguration>/) inb = 0
    next
}
{ print }
' "$F" > "$TMP" || { echo "AWK FAILED"; exit 1; }

grep -q "GatewayAddress\">$GW<" "$TMP" || { echo "VERIFY FAILED"; exit 1; }

cp -f "$TMP" "$F"
chown system:system "$F"
chmod 600 "$F"
rm -f "$TMP"
echo "OK: $IP/$PFX gw=$GW dns=$D1 (reboot to apply)"
