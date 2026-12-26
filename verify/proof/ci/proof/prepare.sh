#!/bin/bash
# Scratch changes for the network proof's test build only: trust the job's own CA, and ask the job's server for the
# weather and the city name. The tile code stays as it is. Use: prepare.sh <folder for the certificates>
set -euo pipefail
D=$1; cd "$(dirname "$0")/../.."; mkdir -p "$D"
ca() { openssl req -x509 -newkey rsa:2048 -nodes -keyout "$D/$1.key" -out "$D/$1.pem" -days 3000 -subj "/CN=proof test $1" -addext basicConstraints=critical,CA:TRUE 2>/dev/null; }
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
cp "$D/testca.pem" res/raw/proof_ca.pem
sed -i 's|<certificates src="system" />|&<certificates src="@raw/proof_ca" />|' res/xml/network_security.xml
W=src/io/github/eatheun/broady/core/Weather.java
sed -i -e 's|https://api.open-meteo.com/v1/forecast|https://10.0.2.2:8443/weather|' -e 's|-> geocode(app, lang, la, lo), left|-> "Nearville", left|' "$W"
grep -q '10.0.2.2:8443' "$W"; grep -q Nearville "$W"
