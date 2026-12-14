#!/bin/sh
# Lanza 30 peticiones y cuenta cuántas atiende cada pod
for i in $(seq 30); do
  curl -s http://localhost:30080/prueba | grep -o 'vtt-web-[a-z0-9]*-[a-z0-9]*' | head -n1
done | sort | uniq -c
