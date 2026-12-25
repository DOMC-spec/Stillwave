"""Combine scheduler and service Android fakes; production AlarmScheduler/Service run together."""
import runpy,sys
from pathlib import Path
src=Path(sys.argv[1])
defs=runpy.run_path(str(Path(__file__).with_name('alarmstubs.py')))['data']
def path(name):return src/(name.replace('.','/')+'.java')
def add(name,body):
    p=path(name);s=p.read_text();p.write_text(s[:-1]+body+'}')
for name in ['android.app.AlarmManager','android.net.Uri','android.provider.Settings','android.app.Activity','android.app.PendingIntent']:
    p=path(name);p.parent.mkdir(parents=True,exist_ok=True)
    package,cls=name.rsplit('.',1)
    p.write_text('package '+package+';public class '+cls+(' extends android.content.Context' if cls=='Activity' else '')+'{'+defs[name]+'}')
add('android.app.PendingIntent','public static PendingIntent getService(android.content.Context c,int n,android.content.Intent i,int f){return null;}public static PendingIntent getForegroundService(android.content.Context c,int n,android.content.Intent i,int f){return null;}')
p=path('android.app.PendingIntent');p.write_text(p.read_text().replace('i.action','i.getAction()').replace('i.uri.raw','i.getData().raw'))
extra='public static final String ALARM_SERVICE="alarm";public final android.app.AlarmManager am=new android.app.AlarmManager();public Object getSystemService(String k){return am;}public Object getContentResolver(){return this;}'
if 'getPackageName()' not in path('android.content.Context').read_text():extra+='public String getPackageName(){return "test.stillwave";}'
add('android.content.Context',extra+'public boolean allowForeground=true;')
p=path('android.content.Context');p.write_text(p.read_text().replace('queued=i;return null;', 'if(!allowForeground)return null;queued=i;return this;'))
add('android.content.Intent','public static final String ACTION_MAIN="main";public static final int FLAG_ACTIVITY_NEW_TASK=4;private android.net.Uri uri;public Intent(String a,android.net.Uri u){action=a;uri=u;}public Intent setData(android.net.Uri u){uri=u;return this;}public android.net.Uri getData(){return uri;}')
add('android.content.SharedPreferences','public SharedPreferences clear(){d.clear();return this;}public boolean commit(){return true;}'+''.join('public '+t+' get'+k+'(String key,'+t+' v){return ('+t+')d.getOrDefault(key,v);} public SharedPreferences put'+k+'(String key,'+t+' v){d.put(key,v);return this;}' for k,t in [('String','String'),('Long','long'),('Int','int')]))
add('io.domc.stillwave.WakeStartLease','static String acquire(android.content.Context c){return null;}')
