# On the device: the CPU time so far of the processes that matter, whole and by thread. Printed for cpu_table.py.
echo "UP $(cat /proc/uptime)"
head -1 /proc/stat
for n in io.github.eatheun.broady system_server surfaceflinger net.osmand com.google.android.gms.persistent \
    com.android.systemui android.hardware.gnss@2.0-service android.hardware.gnss@1.0-service adbd logd; do
    for p in $(pidof $n); do
        echo "P $n $p $(sed 's/.*) //' /proc/$p/stat | cut -d' ' -f12,13)"
        case $n in io*|system_server|surfaceflinger)
            for t in /proc/$p/task/*; do echo "T $n ${t##*/} $(cat $t/schedstat 2>/dev/null) $(cat $t/comm 2>/dev/null)"; done ;;
        esac
    done
done
