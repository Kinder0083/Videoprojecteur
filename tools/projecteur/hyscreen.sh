#!/system/bin/sh
# hyscreen.sh v5 - trapeze, zoom numerique et prereglages du HY350 Max
# v5 (prise d'origine) : la nettete est reperee par rapport au capteur de fin de course du moteur
#   (1er champ de motor_ctrl = 01 en butee basse). "home" y descend et note la butee ; les prereglages
#   enregistrent un ecart a la butee (focusoff), insensible a la derive du compteur de pas.
# Source de verite : persist.display.keystone_* (marges de chaque coin, ecrites par setKeystoreValue)
# v4 (service resident) : applique le trapeze via un service resident (hyks daemon) -> ~0.2s au lieu de ~1.7s, avec repli direct.
D=/sdcard/hy350_presets; mkdir -p $D
W=1920; H=1080
K=persist.display.keystone_
export CLASSPATH=/data/local/tmp/hyks.jar:/system/framework/com.softwinner.tv.jar
FF=/data/local/tmp/hyks.fifo; AK=/data/local/tmp/hyks.ack
cur(){ echo "$(getprop ${K}ltx) $(getprop ${K}lty) $(getprop ${K}rtx) $(getprop ${K}rty) $(getprop ${K}lbx) $(getprop ${K}lby) $(getprop ${K}rbx) $(getprop ${K}rby)"; }
dalive(){ ps -A -o ARGS 2>/dev/null | grep -q '[H]yKs daemon'; }
dstart(){
  [ -p $FF ] || { rm -f $FF; mknod $FF p 2>/dev/null || mkfifo $FF 2>/dev/null; }
  setsid nohup app_process /system/bin HyKs daemon $FF $AK >/dev/null 2>&1 </dev/null &
  i=0; while [ $i -lt 60 ]; do grep -q READY $AK 2>/dev/null && break; sleep 0.05; i=$((i+1)); done
}
setq(){
  dalive || dstart
  printf '100.0 100.0 %s %s %s %s %s %s %s %s\n' "$1" "$2" "$3" "$4" "$5" "$6" "$7" "$8" > $AK.in
  : > $AK; ok=
  timeout 3 sh -c "cat $AK.in > $FF" 2>/dev/null && { i=0; while [ $i -lt 80 ]; do grep -q '^OK' $AK 2>/dev/null && { ok=1; break; }; sleep 0.02; i=$((i+1)); done; }
  [ -z "$ok" ] && app_process /system/bin HyKs set 100.0 100.0 "$1" "$2" "$3" "$4" "$5" "$6" "$7" "$8" >/dev/null 2>&1
  set -- $(cur); setprop persist.sys.zoom.value "$5,$6,$1,$2,$3,$4,$7,$8"; mkdir -p $D; echo "$*" > $D/dernier.coins
}
MC=/sys/devices/platform/motor_ctr/motor_ctrl
focus(){ cut -d. -f2 $MC | sed "s/^0*\([0-9]\)/\1/"; }
butee(){ [ "$(cut -d. -f1 $MC)" = "01" ]; }
HF=/data/local/tmp/focus_home
num(){ case "$1" in ''|*[!0-9-]*) return 1;; esac; return 0; }
case "$1" in
 daemon) dalive && { echo "deja actif"; exit 0; }; dstart; dalive && echo "OK daemon demarre" || echo "ERR daemon";;
 zoom)
  n=$2; num "$n" || { echo "ERR zoom"; exit 1; }; [ $n -lt 0 ] && n=0; [ $n -gt 20 ] && n=20
  old=$(getprop persist.sys.zoom_value); num "$old" || old=0
  dx=$(( (n - old) * W / 100 )); dy=$(( (n - old) * H / 100 ))
  set -- $(cur); setq $(( $1+dx )) $(( $2+dy )) $(( $3+dx )) $(( $4+dy )) $(( $5+dx )) $(( $6+dy )) $(( $7+dx )) $(( $8+dy )) >/dev/null
  setprop persist.sys.zoom_value $n; echo "OK zoom=$n coins=$(cur)";;
 corner)
  c=$2; dx=$3; dy=$4; num "$dx" && num "$dy" || { echo "ERR dx dy"; exit 1; }
  set -- $(cur)
  case "$c" in
   LT) setq $(( $1+dx )) $(( $2+dy )) $3 $4 $5 $6 $7 $8;;
   RT) setq $1 $2 $(( $3-dx )) $(( $4+dy )) $5 $6 $7 $8;;
   LB) setq $1 $2 $3 $4 $(( $5+dx )) $(( $6-dy )) $7 $8;;
   RB) setq $1 $2 $3 $4 $5 $6 $(( $7-dx )) $(( $8-dy ));;
   *) echo "ERR coin"; exit 1;;
  esac >/dev/null; echo "OK coin=$c coins=$(cur)";;
 rect)
  n=$(getprop persist.sys.zoom_value); num "$n" || n=0
  x=$(( n * W / 100 )); y=$(( n * H / 100 ))
  setq $x $y $x $y $x $y $x $y >/dev/null; echo "OK rect zoom=$n";;
 reapply)
  c=$(cat $D/dernier.coins 2>/dev/null); [ -n "$c" ] || c=$(cur); setq $c >/dev/null; echo "OK reapply $(cur)";;
 fmove)
  n=$2; num "$n" || { echo "ERR pas"; exit 1; }
  [ $n -gt 400 ] && n=400; [ $n -lt -400 ] && n=-400
  i=0; while [ $n -ne 0 ] && [ $i -lt 40 ]; do
   if [ $n -gt 0 ]; then s=$n; [ $s -gt 15 ] && s=15; echo -n $((256+s)) > $MC; n=$((n-s)); else s=$((0-n)); [ $s -gt 15 ] && s=15; echo -n $((512+s)) > $MC; n=$((n+s)); fi
   sleep 0.35; i=$((i+1))
  done; echo "OK fmove focus=$(focus)";;
 fgoto)
  t=$2; num "$t" || { echo "ERR position"; exit 1; }
  i=0; last=-1
  while [ $i -lt 60 ]; do
   p=$(focus); d=$((t-p)); [ $d -eq 0 ] && break
   [ "$p" = "$last" ] && [ $i -gt 2 ] && { echo "WARN butee a $p"; break; }
   last=$p
   if [ $d -gt 0 ]; then s=$d; [ $s -gt 15 ] && s=15; echo -n $((256+s)) > $MC; else s=$((0-d)); [ $s -gt 15 ] && s=15; echo -n $((512+s)) > $MC; fi
   sleep 0.35; i=$((i+1))
  done; echo "OK fgoto cible=$t focus=$(focus)";;
 home)
  i=0; last=-1
  while ! butee && [ $i -lt 70 ]; do
   p=$(focus); [ "$p" = "$last" ] && [ $i -gt 2 ] && break
   last=$p; echo -n $((512+15)) > $MC; sleep 0.35; i=$((i+1))
  done
  if butee; then b=$(focus); echo $b > $HF; echo "OK home butee=$b"; else echo "ERR home : butee non detectee (focus=$(focus))"; exit 1; fi;;
 boot)
  sh $0 home || exit 1
  n=${2:-0}; [ -f $D/$n.conf ] && sh $0 load $n || echo "OK boot sans prereglage $n";;
 save)
  n=$2; num "$n" || { echo "ERR numero"; exit 1; }
  f=$D/$n.conf; fo=$(focus); b=$(cat $HF 2>/dev/null)
  { echo "version=2"; echo "zoom=$(getprop persist.sys.zoom_value)"; echo "coins=$(cur)"; echo "focus=$fo"; num "$b" && echo "focusoff=$((fo-b))"; echo "date=$(date '+%d/%m %H:%M')"; } > $f
  echo "OK save $n"; cat $f;;
 load)
  n=$2; f=$D/$n.conf; [ -f $f ] || { echo "ERR absent $n"; exit 1; }
  if grep -q '^version=2' $f; then
   z=$(grep '^zoom=' $f | cut -d= -f2); q=$(grep '^coins=' $f | cut -d= -f2)
  else
   z=$(grep '^persist.sys.zoom_value=' $f | cut -d= -f2)
   q="$(grep '^persist.display.keystone_ltx=' $f | cut -d= -f2) $(grep '^persist.display.keystone_lty=' $f | cut -d= -f2) $(grep '^persist.display.keystone_rtx=' $f | cut -d= -f2) $(grep '^persist.display.keystone_rty=' $f | cut -d= -f2) $(grep '^persist.display.keystone_lbx=' $f | cut -d= -f2) $(grep '^persist.display.keystone_lby=' $f | cut -d= -f2) $(grep '^persist.display.keystone_rbx=' $f | cut -d= -f2) $(grep '^persist.display.keystone_rby=' $f | cut -d= -f2)"
  fi
  setq $q >/dev/null; num "$z" && setprop persist.sys.zoom_value $z
  fo=$(grep "^focus=" $f | cut -d= -f2); of=$(grep "^focusoff=" $f | cut -d= -f2); b=$(cat $HF 2>/dev/null)
  num "$of" && num "$b" && fo=$((b+of))
  num "$fo" && [ "$3" != "sansfocus" ] && sh $0 fgoto $fo >/dev/null
  echo "OK load $n coins=$(cur)";;
 show)
  echo "zoom=$(getprop persist.sys.zoom_value) coins=$(cur) focus=$(focus) butee=$(cat $HF 2>/dev/null)"
  for f in $D/*.conf; do [ -f $f ] && echo "preset $(basename $f .conf): $(grep -E '^(zoom|date|persist.sys.zoom_value)=' $f | tr '\n' ' ')"; done;;
 *) echo "usage: daemon | fmove N | fgoto P | home | boot [N] | zoom N | corner LT|RT|LB|RB dx dy | rect | reapply | save N | load N | show";;
esac
