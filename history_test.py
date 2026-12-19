"""Run History.java against desktop SQLite with narrow Android adapters."""
import tempfile,pathlib,subprocess
src=pathlib.Path('History.java').read_text()
src='\n'.join(l for l in src.splitlines() if not l.startswith(('import android.','import org.json.')))
stub=r'''
import java.io.*;
import java.util.Base64;
class Context {}
class Main {
 static void put(JSONObject obj,String key,Object value){obj.put(key,value);}
}
class JSONObject extends HashMap<String,Object>{
 JSONArray optJSONArray(String key){return (JSONArray)get(key);}
}
class JSONArray extends ArrayList<Object>{
 int length(){return size();}
 JSONObject optJSONObject(int i){return (JSONObject)get(i);}
 String optString(int i){return (String)get(i);}
}
class SQLiteOpenHelper {
 static SQLiteDatabase db;
 SQLiteOpenHelper(Context ctx,String path,Object x,int v){
  if(db==null){db=new SQLiteDatabase();((History)this).onCreate(db);}
 }
 SQLiteDatabase getWritableDatabase(){return db;}
 SQLiteDatabase getReadableDatabase(){return db;}
}
class Cursor implements AutoCloseable {
 List<String[]> rows=new ArrayList<>();
 int pos=-1;
 public void close(){}
 boolean moveToNext(){return ++pos<rows.size();}
 boolean moveToFirst(){pos=-1;return moveToNext();}
 String getString(int n){return rows.get(pos)[n];}
 int getInt(int n){return Integer.parseInt(getString(n));}
 long getLong(int n){return Long.parseLong(getString(n));}
}
class SQLiteDatabase {
 Process p;PrintWriter writer;BufferedReader reader;boolean ok;
 SQLiteDatabase(){
  try{
   p=new ProcessBuilder("python","-u",System.getProperty("sql")).redirectError(ProcessBuilder.Redirect.INHERIT).start();
   writer=new PrintWriter(p.getOutputStream(),true);
   reader=new BufferedReader(new InputStreamReader(p.getInputStream()));
  }catch(Exception e){throw new RuntimeException(e);}
 }
 void beginTransaction(){ok=false;execSQL("BEGIN");}
 void setTransactionSuccessful(){ok=true;}
 void endTransaction(){execSQL(ok?"COMMIT":"ROLLBACK");}
 void execSQL(String sql,Object... objects){rawQuery(sql,objects);}
 Cursor rawQuery(String sql,Object[] args){
  try{
   String s=sql;for(Object o:args)s+="|"+Base64.getEncoder().encodeToString(o.toString().getBytes());
   writer.println(s);
   Cursor c=new Cursor();
   for(;;){
    String line=reader.readLine();if(line.equals("."))return c;
    String[] row=line.split("[|]",-1);
    for(int i=0;i<row.length;i++)row[i]=new String(Base64.getDecoder().decode(row[i]));
    c.rows.add(row);
   }
  }catch(Exception ex){throw new RuntimeException(ex);}
 }
}
class HistoryTest {
 static JSONArray people(String answer){
  JSONArray people=new JSONArray(),chats=new JSONArray(),msgs=new JSONArray();
  JSONObject person=new JSONObject(),chat=new JSONObject();
  people.add(person);person.put("chats",chats);chats.add(chat);chat.put("messages",msgs);
  msgs.add("Кому отдали ключи?");if(answer!=null)msgs.add(answer);
  return people;
 }
 public static void main(String[] args){
  History h=new History(new Context());
  JSONArray old=people("Лизе");
  h.migrate(old);h.migrate(old);
  String id="legacy-0-0";
  assert h.count(id)==1;
  h.migrate(people("Лизе"));assert h.count(id)==1;
  boolean aborted=false;
  try{h.migrate(people(null));}catch(IllegalStateException ex){aborted=true;}
  assert aborted&&h.count(id)==1;
  assert h.first(id).startsWith("Кому");
  assert h.page(id,1,1).get(0)[2].equals("");
  for(int n=0;n<40;n++)h.append(id,"В дороге "+n,"Продолжим путь");
  h.append("other","Ключи?","Яну");
  assert h.count(id)==41&&h.count("other")==1;
  List<String[]> page=h.page(id,41,20);
  assert page.size()==20&&page.get(19)[0].endsWith("39")&&!page.get(19)[2].isEmpty();
  assert h.byDate(id,"сегодня",41,12,Recall.dayRange("сегодня",System.currentTimeMillis())).size()==12;
  assert h.byDate(id,"вчера",41,12,Recall.dayRange("вчера",System.currentTimeMillis())).isEmpty();
  String hit=h.recall(id,"У кого ключ?",33,null);
  assert hit.contains("Лизе")&&!hit.contains("Яну");
  assert h.matches(id,"дороге",41,12).size()==12;
  assert h.matches(id,"? ' --",41,12).isEmpty();
  assert h.matches(id,"ключи Лизе",41,12).size()==1;
  assert h.recall("other","ключ",0,null).isEmpty();
  System.out.println("History migration, retry, malformed input, pagination, time, isolation, lookup OK");
  SQLiteOpenHelper.db.writer.close();
 }
}
'''
with tempfile.TemporaryDirectory() as td:
 path=pathlib.Path(td)
 sql=path/'sql.py'
 sql.write_text(r'''
import sqlite3,sys,base64
db=sqlite3.connect(':memory:',isolation_level=None)
for line in sys.stdin:
 s,*args=line.rstrip('\n').split('|')
 for row in db.execute(s,[base64.b64decode(a).decode() for a in args]):
  print('|'.join(base64.b64encode(str(i).encode()).decode() for i in row))
 print('.')
''')
 java=path/'History.java'
 java.write_text(src.replace('final class History',stub+'\nfinal class History'))
 subprocess.run(['java','-cp','/tmp/ec/usr/share/java/eclipse-jdt-core.jar','org.eclipse.jdt.internal.compiler.batch.Main','-proc:none','-17','-nowarn','-d',td,'Recall.java',str(java)],check=True)
 subprocess.run(['java','-ea','-Dsql='+str(sql),'-cp',td,'chat.piwa.HistoryTest'],check=True)
