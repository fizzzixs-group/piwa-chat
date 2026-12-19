package chat.piwa;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;

final class History extends SQLiteOpenHelper {
 History(Context c){super(c,"stories.db",null,1);}
 public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE turns(chat TEXT, n INTEGER, ask TEXT, reply TEXT, stamp INTEGER, PRIMARY KEY(chat,n))");
  db.execSQL("CREATE INDEX turn_time ON turns(chat,stamp)");
  db.execSQL("CREATE TABLE words(chat TEXT, term TEXT, n INTEGER, PRIMARY KEY(chat,term,n))");
 }
 public void onUpgrade(SQLiteDatabase d,int a,int b){throw new IllegalStateException();}
 private void write(SQLiteDatabase db,String id,int n,String ask,String reply,long stamp){
  db.execSQL("INSERT INTO turns VALUES(?,?,?,?,?)",new Object[]{id,n,ask,reply,stamp});
  for(String word:Recall.keys(ask+" "+reply))
   db.execSQL("INSERT INTO words VALUES(?,?,?)",new Object[]{id,word,n});
 }
 void migrate(JSONArray people){
  SQLiteDatabase db=getWritableDatabase();
  db.beginTransaction();
  try{
   for(int i=0;i<people.length();i++){
    JSONArray chats=people.optJSONObject(i).optJSONArray("chats");
    for(int j=0;j<chats.length();j++){
     JSONObject c=chats.optJSONObject(j);JSONArray a=c.optJSONArray("messages");
     if(a==null)continue;
     if(a.length()%2!=0)throw new IllegalStateException("Incomplete legacy chat");
     String id="legacy-"+i+"-"+j;
     db.execSQL("DELETE FROM words WHERE chat=?",new Object[]{id});
     db.execSQL("DELETE FROM turns WHERE chat=?",new Object[]{id});
     for(int k=0;k<a.length();k+=2)write(db,id,k/2+1,a.optString(k),a.optString(k+1),0);
     Main.put(c,"id",id);c.remove("messages");
    }
   }
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 int count(String id){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT IFNULL(MAX(n),0) FROM turns WHERE chat=?",new String[]{id})){c.moveToFirst();return c.getInt(0);}
 }
 void append(String id,String ask,String reply){
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{write(db,id,count(id)+1,ask,reply,System.currentTimeMillis());db.setTransactionSuccessful();}
  finally{db.endTransaction();}
 }
 String first(String id){
  try(Cursor c=getReadableDatabase().rawQuery("SELECT ask FROM turns WHERE chat=? AND n=1",new String[]{id})){
   return c.moveToFirst()?c.getString(0):"Новый чат";
  }
 }
 List<String[]> page(String id,int end,int size){
  List<String[]> rows=new ArrayList<>();
  try(Cursor c=getReadableDatabase().rawQuery("SELECT ask,reply,stamp FROM turns WHERE chat=? AND n>? AND n<=? ORDER BY n",new String[]{id,""+(end-size),""+end})){
   while(c.moveToNext())rows.add(new String[]{c.getString(0),c.getString(1),Recall.time(c.getLong(2)),Long.toString(c.getLong(2))});
  }
  return rows;
 }
 List<String[]> matches(String id,String ask,int end,int limit){
  List<String[]> out=new ArrayList<>();
  if(end<1)return out;
  List<String> args=new ArrayList<>(Arrays.asList(id,""+end));StringJoiner marks=new StringJoiner(",");
  for(String word:Recall.keys(ask)){marks.add("?");args.add(word);if(args.size()==18)break;}
  if(args.size()==2)return out;
  args.add(""+limit);
  String sql="SELECT ask,reply,stamp FROM turns JOIN (SELECT chat,n FROM words WHERE chat=? AND n<=? AND term IN ("+marks+") GROUP BY chat,n ORDER BY COUNT(*) DESC,n DESC LIMIT ?) USING(chat,n) ORDER BY n DESC";
  try(Cursor c=getReadableDatabase().rawQuery(sql,args.toArray(new String[0]))){
   while(c.moveToNext())out.add(new String[]{c.getString(0),c.getString(1),Recall.time(c.getLong(2))});
  }
  return out;
 }
 List<String[]> byDate(String id,String ask,int end,int limit,long[] range){
  if(range==null)return matches(id,ask,end,limit);
  List<String[]> rows=new ArrayList<>();
  Set<String> terms=Recall.keys(ask);
  String query="SELECT ask,reply,stamp FROM turns WHERE chat=? AND stamp>=? AND stamp<? AND n<=? ORDER BY stamp DESC,n DESC LIMIT 100";
  try(Cursor c=getReadableDatabase().rawQuery(query,new String[]{id,""+range[0],""+range[1],""+end})){
   while(c.moveToNext()){
    Set<String> keys=Recall.keys(c.getString(0)+" "+c.getString(1));keys.retainAll(terms);
    rows.add(new String[]{c.getString(0),c.getString(1),Recall.time(c.getLong(2)),""+keys.size()});
   }
  }
  rows.sort((a,b)->Integer.compare(Integer.parseInt(b[3]),Integer.parseInt(a[3])));
  return rows.subList(0,Math.min(rows.size(),limit));
 }
 String recall(String id,String ask,int end,long[] range){
  List<String[]> hits=byDate(id,ask,end,2,range);
  Collections.reverse(hits);
  StringBuilder r=new StringBuilder();
  for(String[] row:hits)
   r.append("\nРанее ").append(row[2]).append(" игрок: ").append(Recall.cut(row[0],135)).append(" Ответ: ").append(Recall.cut(row[1],158));
  return r.toString();
 }
}
