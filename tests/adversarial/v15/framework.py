"""Join existing Android test doubles at the app's OS boundary, not the scheduler/service boundary.

The actual scheduler, manifest receiver, wake-lease bridge, playback service and Android
mixer/score adapter compile from the candidate. A simulated OS owns clock delivery.
"""
from pathlib import Path
import sys, subprocess, shutil

root, work = map(Path, sys.argv[1:]); adv = root / 'tests/adversarial'
# Some historical fixtures emit generated stubs alongside the Python script; run a
# private copy even when testing a different agent's read-only material.
suite=work/'fixture_source'; (suite/'v12').mkdir(parents=True)
shutil.copy(adv/'v12/engine_framework.py',suite/'v12')
for helper in adv.glob('*.py'): shutil.copy(helper,suite)
subprocess.run([sys.executable, suite/'v12/engine_framework.py', work], check=True)
shutil.copy(adv/'alarmstubs.py', work/'alarmstubs.py')
subprocess.run([sys.executable, work/'alarmstubs.py'], check=True)
src=work/'servicestubs'

def dest(name): return src / (name.replace('.', '/')+'.java')
def put(name, source):
    p=dest(name); p.parent.mkdir(parents=True,exist_ok=True); p.write_text(source)
def extend(name, body):
    p=dest(name); put(name, p.read_text().rstrip()[:-1]+body+'}')
for name in ['android.app.Activity','android.net.Uri','android.provider.Settings']:
    p=dest(name); p.parent.mkdir(parents=True,exist_ok=True); shutil.copy(work/'alarmstubs'/p.relative_to(src),p)
# Actual receiver transfers this timed CPU lease into actual service. No Android wake behavior is claimed.
dest('io.domc.stillwave.WakeStartLease').unlink(missing_ok=True)
p=dest('android.os.PowerManager'); t=p.read_text();
if 'acquire(long' not in t: p.write_text(t.replace('public void acquire()', 'public void acquire(long timeout){held=true;}public void acquire()'))
# Distinct preference namespaces survive cold service recreation. Android apply/commit are
# atomic at the in-memory visibility boundary. Disk durability is deliberately not simulated.
put('android.content.SharedPreferences','''package android.content;
import java.util.*;
public class SharedPreferences {
 public final Map<String,Object> d=new HashMap<>(); public boolean contains(String k){return d.containsKey(k);}
 public Map<String,?> getAll(){return new HashMap<>(d);} public boolean getBoolean(String k,boolean v){return (Boolean)d.getOrDefault(k,v);}
 public String getString(String k,String v){return (String)d.getOrDefault(k,v);} public float getFloat(String k,float v){return (Float)d.getOrDefault(k,v);}
 public long getLong(String k,long v){return (Long)d.getOrDefault(k,v);} public int getInt(String k,int v){return (Integer)d.getOrDefault(k,v);}
 public Set<String> getStringSet(String k,Set<String> v){return (Set<String>)d.getOrDefault(k,v);}
 public Editor edit(){return new Editor();} public class Editor {boolean erase;Map<String,Object> changed=new HashMap<>();
 public Editor clear(){erase=true;return this;} public Editor remove(String k){changed.put(k,null);return this;}
 public Editor putString(String k,String v){changed.put(k,v);return this;} public Editor putStringSet(String k,Set<String> v){changed.put(k,new HashSet<>(v));return this;}
 public Editor putLong(String k,long v){changed.put(k,v);return this;} public Editor putInt(String k,int v){changed.put(k,v);return this;}
 public Editor putBoolean(String k,boolean v){changed.put(k,v);return this;} public Editor putFloat(String k,float v){changed.put(k,v);return this;}
 public void apply(){commit();} public boolean commit(){synchronized(d){if(erase)d.clear();for(Map.Entry<String,Object> m:changed.entrySet()){if(m.getValue()==null)d.remove(m.getKey());else d.put(m.getKey(),m.getValue());}}return true;}
 }}''')
p=dest('android.content.Context'); t=p.read_text().replace('queued=i;return null;', 'queued=i;return i;'); p.write_text(t)
if 'ALARM_SERVICE' not in dest('android.content.Context').read_text(): extend('android.content.Context','''public static final String ALARM_SERVICE="alarm";public final android.app.AlarmManager am=new android.app.AlarmManager();public Object getSystemService(String k){return am;}public Object getContentResolver(){return this;}''')
if 'ACTION_MAIN' not in dest('android.content.Intent').read_text(): extend('android.content.Intent','''public static final String ACTION_MAIN="main";public static final int FLAG_ACTIVITY_NEW_TASK=4;public android.net.Uri uri;public Intent(String a,android.net.Uri u){action=a;uri=u;}public Intent setData(android.net.Uri u){uri=u;return this;}public android.net.Uri getData(){return uri;}''')
if 'getBooleanExtra' not in dest('android.content.Intent').read_text(): extend('android.content.Intent','''public Intent putExtra(String k,boolean v){d.put(k,v);return this;} public boolean getBooleanExtra(String k,boolean v){return (Boolean)d.getOrDefault(k,v);}''')
put('android.app.PendingIntent','''package android.app;
import android.content.*; import java.util.*;
public class PendingIntent {public static final int FLAG_IMMUTABLE=1,FLAG_UPDATE_CURRENT=2,FLAG_NO_CREATE=4;public final Intent i;final String key;static final Map<String,PendingIntent> all=new HashMap<>(); PendingIntent(String k,Intent i){this.key=k;this.i=i;}public void cancel(){all.remove(key);}
 public static PendingIntent getBroadcast(Context c,int n,Intent i,int f){String k=n+"/"+i.getAction()+"/"+i.getData().raw;return (f&FLAG_NO_CREATE)!=0?all.get(k):all.computeIfAbsent(k,x->new PendingIntent(x,i));}
 public static PendingIntent getActivity(Context c,int n,Intent i,int f){return new PendingIntent("activity",i);}public static PendingIntent getService(Context c,int n,Intent i,int f){return new PendingIntent("service",i);}public static PendingIntent getForegroundService(Context c,int n,Intent i,int f){return new PendingIntent("fgs",i);}
}''')
put('android.app.AlarmManager','''package android.app;
import java.util.*;public class AlarmManager { public static final int RTC_WAKEUP=0;
 public boolean exact=true;public boolean canScheduleExactAlarms(){return exact;}
 public final Map<PendingIntent,Long> clocks=new HashMap<>(), precise=new HashMap<>();
 public static class AlarmClockInfo{long at;public AlarmClockInfo(long at,PendingIntent show){this.at=at;}public long getTriggerTime(){return at;}}
 public AlarmClockInfo getNextAlarmClock(){return clocks.isEmpty()?null:new AlarmClockInfo(Collections.min(clocks.values()),null);}
 public void setAlarmClock(AlarmClockInfo a,PendingIntent p){if(!exact)throw new SecurityException();clocks.put(p,a.at);}
 public void setExactAndAllowWhileIdle(int type,long at,PendingIntent p){if(!exact)throw new SecurityException();precise.put(p,at);} public void setExact(int type,long at,PendingIntent p){setExactAndAllowWhileIdle(type,at,p);}
 public void cancel(PendingIntent p){clocks.remove(p);precise.remove(p);}
}''')
