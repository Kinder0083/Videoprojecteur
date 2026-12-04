#!/system/bin/sh
# Journal persistant du HY350 : journal système (logcat) + relevé thermique toutes les 10 s.
# Lancé une fois par démarrage par l'automatisation HA « Calibration au démarrage ».
# L'enregistrement du démarrage précédent est gardé dans journal.prev (utile après une coupure).
D=/data/local/tmp/journal
if pgrep -f 'journal/log -r' >/dev/null; then echo "deja actif"; exit 0; fi
rm -rf $D.prev; [ -d $D ] && mv $D $D.prev; mkdir -p $D
setsid nohup logcat -v time -f $D/log -r 1024 -n 6 </dev/null >/dev/null 2>&1 &
setsid nohup sh -c '
T=/data/local/tmp/journal/temp.log
while true; do
  echo "$(date +%T) cpu=$(cat /sys/class/thermal/thermal_zone0/temp) gpu=$(cat /sys/class/thermal/thermal_zone1/temp) bl=$(cat /sys/class/prj/bl_duty) $(grep -o "fg_rpm=[0-9]*" /sys/class/prj/info) f=$(cat /sys/devices/system/cpu/cpufreq/policy0/scaling_cur_freq)" >> $T
  [ $(wc -c < $T) -gt 300000 ] && mv $T $T.old
  sleep 10
done' journal_temp </dev/null >/dev/null 2>&1 &
echo "OK journal demarre"
