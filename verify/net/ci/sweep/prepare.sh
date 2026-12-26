#!/bin/bash
# Scratch changes for the network sweep's test build only: trust the job's own CA, and ask the job's server for the
# weather and the city name. The tile code stays as it is. Use: prepare.sh <folder for the certificates>
set -euo pipefail
D=$1; cd "$(dirname "$0")/../.."; mkdir -p "$D"
ca() { openssl req -x509 -newkey rsa:2048 -nodes -keyout "$D/$1.key" -out "$D/$1.pem" -days 3000 -subj "/CN=Sweep test $1" -addext basicConstraints=critical,CA:TRUE 2>/dev/null; }
leaf() { # leaf <name> <ca> <san> <start> <end>
    openssl req -newkey rsa:2048 -nodes -keyout "$D/$1.key" -out "$D/$1.csr" -subj "/CN=$1" 2>/dev/null
    printf 'subjectAltName=%s\n' "$3" > "$D/$1.ext"
    mkdir -p "$D/db-$1"; : > "$D/db-$1/index.txt"
    printf '[ca]\ndefault_ca=c\n[c]\ndir=%s\ndatabase=%s/index.txt\nnew_certs_dir=%s\nrand_serial=yes\ndefault_md=sha256\npolicy=p\n[p]\ncommonName=supplied\n' "$D/db-$1" "$D/db-$1" "$D/db-$1" > "$D/$1.cnf"
    openssl ca -batch -notext -config "$D/$1.cnf" -cert "$D/$2.pem" -keyfile "$D/$2.key" -in "$D/$1.csr" -out "$D/$1.pem" -extfile "$D/$1.ext" -startdate "$4" -enddate "$5" 2>/dev/null
}
ca testca; ca otherca
now=$(date -u -d '-30 days' +%Y%m%d%H%M%SZ); end=$(date -u -d '+300 days' +%Y%m%d%H%M%SZ)
leaf good testca IP:10.0.2.2 "$now" "$end"
leaf expired testca IP:10.0.2.2 "$(date -u -d '-90 days' +%Y%m%d%H%M%SZ)" "$(date -u -d '-10 days' +%Y%m%d%H%M%SZ)"
leaf wrongname testca DNS:tiles.example.com "$now" "$end"
leaf unknown otherca IP:10.0.2.2 "$now" "$end"
cp "$D/testca.pem" res/raw/sweep_ca.pem
sed -i 's|<certificates src="system" />|&<certificates src="@raw/sweep_ca" />|' res/xml/network_security.xml
W=src/io/github/eatheun/broady/core/Weather.java
sed -i -e 's|https://api.open-meteo.com/v1/forecast|https://10.0.2.2:8443/weather|' \
    -e 's|-> geocode(app, lang, la, lo), left|-> sweepCity(la), left|' \
    -e 's|^    private static float distance(Location l) {|    private static String sweepCity(double la) {\n        try {\n            String n = get("https://10.0.2.2:8443/city?lat=" + la, 10_000).trim();\n            return n.isEmpty() ? null : n;\n        } catch (Exception e) {\n            return null;\n        }\n    }\n\n&|' "$W"
grep -q 'sweepCity(la), left' "$W"; grep -c '10.0.2.2:8443' "$W"
