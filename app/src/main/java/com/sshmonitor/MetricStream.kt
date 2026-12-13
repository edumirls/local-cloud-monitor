package com.sshmonitor

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Properties

class MetricStream {
    @Volatile private var session: Session? = null
    @Volatile private var channel: ChannelExec? = null
    private val command = """
        export LC_ALL=C
        CPU_PREV=''; CORES_PREV=''; NET_PREV=''; POWER_PREV=''; T_PREV=§(date +%s)
        while :; do
          NOW=§(date +%s); DT=§((NOW-T_PREV)); [ "§DT" -gt 0 ] || DT=1
          STAT=§(cat /proc/stat 2>/dev/null); CPU=§(printf '%s\n' "§STAT" | awk -v p="§CPU_PREV" '§1=="cpu"{u=§2+§3+§4+§7+§8; t=u+§5+§6+§9+§10; if(p!=""){split(p,a,","); du=u-a[1]; dt=t-a[2]; if(dt>0) printf "%.1f",100*du/dt; else printf "0"} else printf "0"; printf ",%d,%d",u,t}')
          CPU_PREV=§(printf '%s' "§CPU" | awk -F, '{print §2 "," §3}'); CPU=§(printf '%s' "§CPU" | cut -d, -f1)
          COUT=§(printf '%s\n' "§STAT" | awk -v p="§CORES_PREV" 'BEGIN{n=split(p,a,"|")} §1 ~ /^cpu[0-9]+§/{u=§2+§3+§4+§7+§8;t=u+§5+§6+§9+§10;i++;du=u-a[(i-1)*2+1];dt=t-a[(i-1)*2+2];if(i<=n/2||dt<=0)x[i]=0;else x[i]=100*du/dt;y=y (y==""?"":",") sprintf("%.1f",x[i]);z=z (z==""?"":"|") u "|" t} END{print y ";" z}')
          CORES=§{COUT%%;*}; CORES_PREV=§{COUT#*;}
          MT=§(awk '§1=="MemTotal:"{print §2}' /proc/meminfo); MA=§(awk '§1=="MemAvailable:"{print §2}' /proc/meminfo); MC=§(awk '§1=="Cached:"{print §2}' /proc/meminfo); ST=§(awk '§1=="SwapTotal:"{print §2}' /proc/meminfo); SF=§(awk '§1=="SwapFree:"{print §2}' /proc/meminfo); [ -n "§MT" ] || MT=0; [ -n "§MA" ] || MA=0; [ -n "§MC" ] || MC=0; [ -n "§ST" ] || ST=0; [ -n "§SF" ] || SF=0
          FREQ=§(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq 2>/dev/null); [ -n "§FREQ" ] || FREQ=§(awk -F: '/cpu MHz/{printf "%.0f",§2*1000;exit}' /proc/cpuinfo); [ -n "§FREQ" ] || FREQ=0
          LOAD=§(awk '{printf "[%s,%s,%s]",§1,§2,§3}' /proc/loadavg); UP=§(awk '{print §1}' /proc/uptime)
          TEMPS='['; SEP=''; for F in /sys/class/thermal/thermal_zone*/temp; do [ -r "§F" ] || continue; V=§(cat "§F" 2>/dev/null); T=§(cat "§{F%/temp}/type" 2>/dev/null); case "§V" in ''|*[!0-9-]*) continue;; esac; C=§(awk -v n="§V" 'BEGIN{if(n>1000)n=n/1000; printf "%.1f",n}'); N=§(printf '%s' "§{T:-thermal}" | tr '[:upper:]' '[:lower:]'); case "§N" in *cpu*|*coretemp*|*k10temp*|*zenpower*|*package*|*x86_pkg*|*tctl*|*tdie*) K=true;; *) K=false;; esac; T=§(printf '%s' "§{T:-thermal}" | tr -cd '[:alnum:]_.-'); TEMPS="§TEMPS§SEP{\"name\":\"§T\",\"celsius\":§C,\"isCpu\":§K}"; SEP=,; done
          for F in /sys/class/hwmon/hwmon*/temp*_input; do [ -r "§F" ] || continue; V=§(cat "§F" 2>/dev/null); L=§{F%_input}_label; T=§(cat "§L" 2>/dev/null); [ -n "§T" ] || T=§(basename "§F" | sed 's/_input//'); H=§(cat "§{F%/*}/name" 2>/dev/null); [ -n "§H" ] && T="§H:§T"; C=§(awk -v n="§V" 'BEGIN{if(n>1000)n=n/1000; printf "%.1f",n}'); N=§(printf '%s' "§T" | tr '[:upper:]' '[:lower:]'); case "§N" in *cpu*|*coretemp*|*k10temp*|*zenpower*|*package*|*x86_pkg*|*tctl*|*tdie*) K=true;; *) K=false;; esac; T=§(printf '%s' "§T" | tr -cd '[:alnum:]_.-'); TEMPS="§TEMPS§SEP{\"name\":\"§T\",\"celsius\":§C,\"isCpu\":§K}"; SEP=,; done; TEMPS="§TEMPS]"
          W='null'; E=§(cat /sys/class/powercap/intel-rapl:0/energy_uj 2>/dev/null); if [ -n "§E" ]; then if [ -n "§POWER_PREV" ]; then W=§(awk -v a="§E" -v b="§POWER_PREV" -v d="§DT" 'BEGIN{x=a-b;if(x<0)x=-x;printf "%.2f",x/d/1000000}'); fi; POWER_PREV=§E; else for F in /sys/class/hwmon/hwmon*/power*_input /sys/class/hwmon/hwmon*/power*_average; do [ -r "§F" ] || continue; V=§(cat "§F" 2>/dev/null); if [ -n "§V" ]; then W=§(awk -v n="§V" 'BEGIN{printf "%.2f",n/1000000}'); break; fi; done; fi
          if [ "§W" = null ]; then for F in /sys/class/power_supply/BAT*/power_now; do [ -r "§F" ] || continue; V=§(cat "§F" 2>/dev/null); if [ -n "§V" ]; then W=§(awk -v n="§V" 'BEGIN{printf "%.2f",n/1000000}'); break; fi; done; fi
          if [ "§W" = null ]; then for F in /sys/class/power_supply/BAT*/voltage_now; do [ -r "§F" ] || continue; V=§(cat "§F" 2>/dev/null); I=§(cat "§{F%voltage_now}current_now" 2>/dev/null); if [ -n "§V" ] && [ -n "§I" ]; then W=§(awk -v v="§V" -v i="§I" 'BEGIN{printf "%.2f",v*i/1000000000000}'); break; fi; done; fi
          DISKS='['; SEP=''; while read -r FS SIZE USED AVAIL PCT MOUNT; do case "§FS" in /dev/*) P=§(printf '%s' "§PCT" | tr -cd '0-9'); [ -n "§P" ] || P=0; DISKS="§DISKS§SEP{\"mount\":\"§MOUNT\",\"used\":§P,\"size\":\"§USED/§SIZE\"}"; SEP=,;; esac; done <<EOF
§(df -P 2>/dev/null | tail -n +2)
EOF
          DISKS="§DISKS]"; RX=0; TX=0; N=§(awk -F: 'NR>2 {gsub(/ /,"",§1);if(§1!="lo"){print §2}}' /proc/net/dev | awk '{a+=§1;b+=§9}END{printf "%.0f,%.0f",a,b}'); if [ -n "§NET_PREV" ]; then RX=§(awk -F, -v n="§N" -v p="§NET_PREV" -v d="§DT" 'BEGIN{split(n,a);split(p,b);printf "%.2f",(a[1]-b[1])/1024/d}'); TX=§(awk -F, -v n="§N" -v p="§NET_PREV" -v d="§DT" 'BEGIN{split(n,a);split(p,b);printf "%.2f",(a[2]-b[2])/1024/d}'); fi; NET_PREV=§N
          USED=§((MT-MA)); SWUSED=§((ST-SF)); printf '{"cpu":%s,"cores":[%s],"freq":%s,"load":%s,"uptime":%s,"memTotal":%s,"memUsed":%s,"memAvailable":%s,"cache":%s,"swapTotal":%s,"swapUsed":%s,"temperatures":%s,"watts":%s,"disks":%s,"rx":%s,"tx":%s}\n' "§{CPU:-0}" "§CORES" "§FREQ" "§LOAD" "§UP" "§MT" "§USED" "§MA" "§MC" "§ST" "§SWUSED" "§TEMPS" "§W" "§DISKS" "§RX" "§TX"
          T_PREV=§NOW; sleep 1
        done
    """.trimIndent().replace('§', '$')

    suspend fun stream(profile: ServerProfile, onSample: (Sample) -> Unit, onError: (String) -> Unit) = withContext(Dispatchers.IO) {
        var backoff = 1L
        while (true) {
            var keyFile: java.io.File? = null
            try {
                val jsch = JSch()
                if (profile.auth == "key") {
                    val path = java.io.File.createTempFile("ssh-monitor", ".key")
                    path.writeText(profile.secret); path.setReadable(false, false); path.setReadable(true, true)
                    keyFile = path; jsch.addIdentity(path.absolutePath)
                }
                val s = jsch.getSession(profile.user, profile.host, profile.port)
                if (profile.auth == "password") s.setPassword(profile.secret)
                s.setConfig("StrictHostKeyChecking", "no")
                s.setServerAliveInterval(15000); s.setServerAliveCountMax(2); s.connect(12000); session = s
                val ch = (s.openChannel("exec") as ChannelExec).apply { setCommand(command.replace("sleep 1", "sleep ${profile.refresh.coerceIn(1, 10)}")); setInputStream(null); connect(12000) }; channel = ch
                val reader = BufferedReader(InputStreamReader(ch.inputStream))
                while (true) {
                    val line = reader.readLine() ?: throw IllegalStateException("El stream SSH se cerró")
                    runCatching { MetricsParser.parse(line) }.onSuccess { onSample(it) }
                    delay((profile.refresh.coerceIn(1, 10) * 1000L - 50).coerceAtLeast(50))
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { onError(e.message ?: "Error SSH"); delay(backoff * 1000); backoff = (backoff * 2).coerceAtMost(30) }
            finally { runCatching { channel?.disconnect() }; runCatching { session?.disconnect() }; keyFile?.delete(); channel = null; session = null }
        }
    }
    suspend fun execute(commandText: String): String = withContext(Dispatchers.IO) {
        val activeSession = session ?: throw IllegalStateException("No hay una sesión SSH activa")
        val errors = java.io.ByteArrayOutputStream()
        val exec = activeSession.openChannel("exec") as ChannelExec
        try {
            exec.setCommand(commandText)
            exec.setErrStream(errors)
            exec.connect(10_000)
            val result = StringBuilder()
            BufferedReader(InputStreamReader(exec.inputStream)).useLines { lines ->
                lines.take(1000).forEach { line -> result.appendLine(line) }
            }
            val stderr = errors.toString(Charsets.UTF_8.name()).trim()
            if (stderr.isNotEmpty()) result.appendLine(stderr)
            result.toString().ifBlank { "(sin salida)" }
        } finally { exec.disconnect() }
    }
    fun close() { runCatching { channel?.disconnect() }; runCatching { session?.disconnect() } }
}
