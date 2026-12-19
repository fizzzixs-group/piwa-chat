package chat.piwa;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.AtomicFile;
import android.net.Uri;
import org.json.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import static android.view.ViewGroup.LayoutParams.*;

public class Main extends Activity {
 static final int bg=0xff171420,panel=0xff262231,accent=0xffffb58d,ink=0xfff5effa,muted=0xffbdb3cc;
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 native int runModel(String file,byte[] prompt);
 JSONArray people=new JSONArray();
 JSONObject person,thread;
 LinearLayout root,feed;
 ScrollView scroll;
 EditText name,desc,input;
 TextView plus,send,status,answer;
 ImageView photo;
 String picture="",system;
 int page=0;
 volatile boolean stop=false,busy=false;
 ByteArrayOutputStream buffer;
 AtomicFile storage;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
 }
 LinearLayout line(boolean horizontal){
  LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?0:1);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
 TextView txt(String s,int size,int color){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);return t;
 }
 TextView button(String s,View.OnClickListener f){
  TextView t=txt(s,16,bg);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.DEFAULT_BOLD);t.setBackground(box(accent,24));pad(t,17,12);t.setMinHeight(dp(48));t.setOnClickListener(f);return t;
 }
 void add(LinearLayout l,View v,int gap){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);p.topMargin=dp(gap);l.addView(v,p);
 }
 void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));}
 EditText field(String hint,int limit){
  EditText e=new EditText(this);e.setHint(hint);e.setTextSize(16);e.setHintTextColor(muted);e.setTextColor(ink);e.setBackground(box(panel,19));pad(e,15,13);
  e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(limit)});return e;
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(Exception e){throw new IllegalStateException(e);}}
 History history;
 boolean save(){
  FileOutputStream out=null;
  try{out=storage.startWrite();out.write(people.toString().getBytes("UTF-8"));storage.finishWrite(out);return true;}
  catch(Exception e){if(out!=null)storage.failWrite(out);toast("Не удалось сохранить данные");return false;}
 }
 public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  storage=new AtomicFile(new File(getFilesDir(),"people.json"));
  try{
   if(storage.getBaseFile().exists())people=new JSONArray(new String(storage.readFully(),"UTF-8"));
   BufferedReader reader=new BufferedReader(new InputStreamReader(getAssets().open("prompt.txt"),"UTF-8"));
   system=reader.readLine();reader.close();
  }catch(Exception e){toast("Ошибка чтения данных");finish();return;}
  history=new History(getApplicationContext());
  worker.execute(()->{
   try{history.migrate(people);runOnUiThread(()->{if(!isDestroyed()){if(save())setup();else finish();}});}
   catch(RuntimeException e){runOnUiThread(()->{toast("Не удалось открыть историю");finish();});}
  });
 }
 File weights(){return new File(getFilesDir(),Model.FILE);}
 void setup(){
  page=3;root=line(false);root.setBackgroundColor(bg);pad(root,24,20);setContentView(root);
  add(root,txt("Piwa Chat",30,ink),0);
  add(root,txt("piwa-nano 0.6  •  610 МиБ",18,accent),14);
  add(root,txt("Новая версия загружает модель целиком. Рекомендуем Wi-Fi. Дальше можно общаться без сети. Переписка остаётся на телефоне.",16,muted),14);
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  bar.setMax(100);add(root,bar,24);
  TextView info=txt("Модель с GitHub Releases",14,muted);add(root,info,10);
  TextView get=button("Скачать модель",null);add(root,get,18);
  TextView pick=button("Выбрать файл GGUF",v->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),9));
  add(root,pick,10);
  get.setOnClickListener(v->{
   if(busy){stop=true;return;}
   transfer(null);
  });
  this.bar=bar;this.info=info;this.get=get;this.pick=pick;
  if(weights().exists()||Model.upgrading(getFilesDir()))transfer(null);
 }
 ProgressBar bar;TextView info,get,pick;
 void transfer(Uri source){
  busy=true;stop=false;pick.setEnabled(false);get.setText("Пауза");info.setText("Подготовка…");
  worker.execute(()->{
   try{
    int[] last={-1};
    Model.Progress progress=n->{
     if(stop)throw new IOException("Приостановлено");
     if(n!=last[0]){
      last[0]=n;
      runOnUiThread(()->{bar.setProgress(n);info.setText(n==100?"Проверка SHA-256…":n+" %");});
     }
    };
    File dst=weights();
    if(source!=null){
     File tmp=new File(getFilesDir(),"import.tmp");
     try{
      try(InputStream in=getContentResolver().openInputStream(source);FileOutputStream out=new FileOutputStream(tmp)){
       if(in==null)throw new IOException("Не удалось открыть файл");
       byte[] b=new byte[131072];int n;long size=0;
       while((n=in.read(b))!=-1){
        size+=n;if(size>Model.SIZE)throw new IOException("Выбери "+Model.FILE);
        out.write(b,0,n);progress.update((int)(size*100/Model.SIZE));
       }
      }
      Model.install(tmp,dst,progress);
      new File(getFilesDir(),Model.PART).delete();
     }finally{tmp.delete();}
    }else if(dst.exists()){
     progress.update(100);
     if(!Model.valid(dst)){dst.delete();throw new IOException("Ошибка проверки. Скачай модель заново.");}
    }else Model.download(dst,progress);
    Model.cleanPrevious(getFilesDir());
    runOnUiThread(()->{busy=false;if(!isDestroyed())home();});
   }catch(Exception e){
    runOnUiThread(()->{
     busy=false;pick.setEnabled(true);get.setText("Продолжить");
     info.setText(stop?"Приостановлено":e.getMessage());
     get.setOnClickListener(v->{if(busy)stop=true;else{transfer(null);}});
    });
   }
  });
 }
 void screen(int n,String title){
  page=n;root=line(false);root.setGravity(Gravity.TOP);root.setBackgroundColor(bg);pad(root,17,12);setContentView(root);
  LinearLayout top=line(true);
  TextView menu=txt(n==1?"‹":"☰",27,accent);menu.setContentDescription(n==1?"Назад":"Чаты");
  menu.setOnClickListener(v->{if(n==1)home();else sidebar();});top.addView(menu,dp(47),dp(50));
  TextView heading=txt(title,21,ink);heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setSingleLine();weight(top,heading);
  plus=button("+",v->{if(n==0)create();else if(n==2&&!busy)newChat(person);});plus.setTextSize(24);pad(plus,0,0);
  plus.setContentDescription(n==0?"Создать персонажа":"Новый чат");
  if(n!=1)top.addView(plus,dp(48),dp(48));
  add(root,top,0);
  scroll=new ScrollView(this);feed=line(false);feed.setGravity(Gravity.TOP);pad(feed,0,8);scroll.addView(feed);
  root.addView(scroll,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
 }
 ImageView avatar(String file){
  ImageView im=new ImageView(this);im.setScaleType(ImageView.ScaleType.CENTER_CROP);im.setBackground(box(0xff433752,40));im.setClipToOutline(true);
  if(file.isEmpty())im.setImageResource(getApplicationInfo().icon);
  else im.setImageBitmap(BitmapFactory.decodeFile(new File(getFilesDir(),file).getPath()));
  return im;
 }
 void home(){
  screen(0,"Piwa Chat");
  add(feed,txt("Твои персонажи",26,ink),16);
  add(feed,txt("piwa-nano 0.6   •   Локально на устройстве",13,accent),5);
  if(people.length()==0){
   LinearLayout card=line(false);card.setBackground(box(panel,24));pad(card,21,24);
   add(card,txt("С кем начнём?",23,ink),0);
   add(card,txt("Придумай имя, характер и первую сцену. Для одного персонажа можно начать несколько историй.",16,muted),12);
   add(card,button("Создать персонажа",v->create()),23);add(feed,card,28);
  }
  for(int i=people.length()-1;i>=0;i--){
   JSONObject p=people.optJSONObject(i);
   LinearLayout row=line(true);row.setBackground(box(panel,20));pad(row,12,14);
   row.addView(avatar(p.optString("pic")),dp(58),dp(58));
   LinearLayout col=line(false);pad(col,12,0);add(col,txt(p.optString("name"),19,ink),0);
   TextView snippet=txt(p.optString("desc"),14,muted);snippet.setMaxLines(2);add(col,snippet,4);
   weight(row,col);row.addView(txt("›",25,accent));
   row.setOnClickListener(v->{JSONArray a=p.optJSONArray("chats");if(a.length()==0)newChat(p);else open(p,a.optJSONObject(a.length()-1));});
   add(feed,row,14);
  }
 }
 void create(){
  screen(1,"Новый персонаж");picture="";
  photo=avatar("");LinearLayout wrap=line(true);wrap.addView(photo,dp(76),dp(76));
  TextView choose=txt("   Выбрать фото",16,accent);pad(choose,6,16);wrap.addView(choose);
  wrap.setOnClickListener(v->startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"),7));add(feed,wrap,22);
  name=field("Например, Саша",40);name.setSingleLine();add(feed,txt("Имя",15,muted),22);add(feed,name,8);
  desc=field("Как говорит персонаж? Где начинается история?",650);desc.setMinLines(5);desc.setGravity(Gravity.TOP);
  add(feed,txt("Характер и сценарий",15,muted),22);add(feed,desc,8);
  add(feed,button("Создать",v->{
   String a=name.getText().toString().trim(),b=desc.getText().toString().trim();
   if(a.isEmpty()||b.isEmpty()){toast("Заполни имя и описание");return;}
   JSONObject p=new JSONObject();put(p,"name",a);put(p,"desc",b);put(p,"pic",picture);put(p,"chats",new JSONArray());
   people.put(p);if(save())home();else people.remove(people.length()-1);
  }),24);
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==9&&result==RESULT_OK&&data!=null&&data.getData()!=null){transfer(data.getData());return;}
  if(code!=7||result!=RESULT_OK||data==null||photo==null)return;
  try{
   Uri u=data.getData();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
   try(InputStream in=getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,o);}
   o.inJustDecodeBounds=false;o.inSampleSize=1;
   while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>640)o.inSampleSize*=2;
   Bitmap b;try(InputStream in=getContentResolver().openInputStream(u)){b=BitmapFactory.decodeStream(in,null,o);}
   String file="photo"+System.currentTimeMillis()+".jpg";
   try(FileOutputStream out=openFileOutput(file,MODE_PRIVATE)){b.compress(Bitmap.CompressFormat.JPEG,88,out);}
   picture=file;photo.setImageBitmap(b);
  }catch(Exception e){toast("Не удалось прочитать фото");}
 }
 void sidebar(){
  if(busy){toast("Останови ответ, чтобы сменить чат");return;}
  Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout l=line(false);l.setGravity(Gravity.TOP);l.setBackgroundColor(bg);pad(l,18,22);
  add(l,button("Мои персонажи",v->{d.dismiss();home();}),0);
  add(l,txt("Истории",22,ink),25);
  if(people.length()==0)add(l,txt("Здесь появятся чаты",15,muted),16);
  for(int i=people.length()-1;i>=0;i--){
   JSONObject p=people.optJSONObject(i);JSONArray a=p.optJSONArray("chats");
   TextView b=txt(p.optString("name")+"    ＋",18,accent);pad(b,0,12);
   b.setOnClickListener(v->{d.dismiss();newChat(p);});add(l,b,14);
   for(int j=a.length()-1;j>=0;j--){
    JSONObject c=a.optJSONObject(j);
    TextView t=txt(history.first(c.optString("id")),16,ink);t.setMaxLines(2);pad(t,12,12);t.setBackground(box(panel,14));
    t.setOnClickListener(v->{d.dismiss();open(p,c);});add(l,t,6);
   }
  }
  ScrollView s=new ScrollView(this);s.setBackgroundColor(bg);s.addView(l);d.setContentView(s);
  Window w=d.getWindow();w.setGravity(Gravity.LEFT);w.setLayout(Math.min(dp(340),(int)(getResources().getDisplayMetrics().widthPixels*.86)),MATCH_PARENT);
  d.setCanceledOnTouchOutside(true);d.show();
 }
 void newChat(JSONObject p){
  JSONObject c=new JSONObject();put(c,"id",java.util.UUID.randomUUID().toString());JSONArray chats=p.optJSONArray("chats");chats.put(c);if(save())open(p,c);else chats.remove(chats.length()-1);
 }
 TextView bubble(String s,boolean user){
  LinearLayout row=line(true);row.setGravity(user?Gravity.RIGHT:Gravity.LEFT);
  TextView t=txt(s,16,user?bg:ink);t.setTextIsSelectable(true);t.setBackground(box(user?accent:panel,18));pad(t,14,11);
  t.setMaxWidth((int)(getResources().getDisplayMetrics().widthPixels*.8));row.addView(t);add(feed,row,10);return t;
 }
 void bottom(){scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
 String id(){return thread.optString("id");}
 java.util.List<JSONObject> cast(){
  java.util.List<JSONObject> list=new java.util.ArrayList<>();list.add(person);
  JSONArray extras=thread.optJSONArray("cast");
  if(extras!=null)for(int i=0;i<extras.length()&&list.size()<3;i++){
   JSONObject p=people.optJSONObject(extras.optInt(i,-1));if(p!=null&&!list.contains(p))list.add(p);
  }
  return list;
 }
 void searchDialog(EditText memo){
  Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout body=line(false);pad(body,20,20);body.setBackgroundColor(bg);
  add(body,txt("Поиск по этому чату",22,ink),0);
  EditText query=field("Например, ключи или вчера",120);query.setSingleLine();add(body,query,14);
  LinearLayout results=line(false);
  TextView find=button("Найти",v->{
   String words=query.getText().toString().trim();
   if(words.isEmpty()){toast("Введи слово");return;}
   v.setEnabled(false);results.removeAllViews();String key=id();
   worker.execute(()->{
    java.util.List<String[]> found;
    try{found=history.byDate(key,words,Integer.MAX_VALUE,12,Recall.dayRange(words,System.currentTimeMillis()));}
    catch(RuntimeException e){runOnUiThread(()->{v.setEnabled(true);toast("Ошибка поиска");});return;}
    runOnUiThread(()->{
     if(isDestroyed()||!d.isShowing())return;
     v.setEnabled(true);
     if(found.isEmpty())add(results,txt("Совпадений нет. Попробуй другое слово.",14,muted),14);
     for(String[] pair:found){
      add(results,txt(pair[2].isEmpty()?"Из прежней версии":pair[2],13,muted),18);
      for(int i=0;i<2;i++){
       String text=(i==0?"Игрок: ":"Ответ: ")+pair[i];
       TextView hit=txt(text,15,ink);hit.setBackground(box(panel,14));pad(hit,12,10);
       hit.setOnClickListener(t->{
        String old=memo.getText().toString().trim();
        String next=old.isEmpty()?text:old+"\n"+text;
        if(next.length()>420){toast("В заметке не хватает места. Выдели и скопируй нужную часть.");return;}
        memo.setText(next);d.dismiss();toast("Добавлено в заметку. Нажми «Сохранить».");
       });hit.setTextIsSelectable(true);add(results,hit,6);
      }
     }
    });
   });
  });
  add(body,find,8);
  add(body,txt("Нажми на реплику, чтобы добавить её в память этого чата.",14,muted),12);
  ScrollView sc=new ScrollView(this);sc.addView(results);body.addView(sc,new LinearLayout.LayoutParams(MATCH_PARENT,0,1));
  add(body,button("Назад",v->d.dismiss()),8);d.setContentView(body);d.show();
 }
 void settings(){
  if(busy)return;
  Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
  LinearLayout l=line(false);pad(l,20,20);l.setBackgroundColor(bg);ScrollView sc=new ScrollView(this);sc.addView(l);d.setContentView(sc);
  add(l,txt("Память и роли",24,ink),0);
  add(l,txt("Постоянные факты о персонаже • все его чаты",14,accent),16);
  EditText profile=field("Например, у Сони есть кот Персик",300);
  profile.setText(person.optString("facts"));add(l,profile,6);
  add(l,txt("Что запомнить только в этом чате",14,accent),14);
  EditText memo=field("События, отношения, обещания",420);
  memo.setText(thread.optString("memo"));add(l,memo,6);
  add(l,button("Найти в истории",v->searchDialog(memo)),8);
  add(l,txt("Время сцены • оставь пустым для часов телефона",14,accent),14);
  EditText clock=field("Например, пятница, 21:15",64);clock.setText(thread.optString("time"));add(l,clock,6);
  add(l,txt("Вместе с "+person.optString("name")+" могут отвечать ещё двое",16,ink),20);
  if(people.length()<2)add(l,txt("Создай ещё персонажей на главном экране.",14,muted),8);
  CheckBox[] choices=new CheckBox[people.length()];
  for(int i=0;i<people.length();i++){
   JSONObject p=people.optJSONObject(i);if(p==person)continue;
   CheckBox v=new CheckBox(this);v.setText(p.optString("name"));v.setTextColor(ink);
   v.setChecked(cast().contains(p));choices[i]=v;add(l,v,5);
  }
  long kb=getDatabasePath("stories.db").length()/1024;
  add(l,txt("В чате пар реплик: "+history.count(id())+". Поиск по словам включён. База всех историй на устройстве занимает "+kb+" КиБ.",14,muted),18);
  add(l,button("Сохранить",v->{
   JSONArray ids=new JSONArray();
   java.util.Set<String> names=new java.util.HashSet<>();names.add(person.optString("name").toLowerCase(java.util.Locale.ROOT));
   for(int i=0;i<choices.length;i++)if(choices[i]!=null&&choices[i].isChecked()){
    if(!names.add(people.optJSONObject(i).optString("name").toLowerCase(java.util.Locale.ROOT))){toast("Выбери персонажей с разными именами");return;}
    ids.put(i);
   }
   if(ids.length()>2){toast("Выбери до двух дополнительных персонажей");return;}
   put(thread,"cast",ids);put(thread,"memo",memo.getText().toString().trim());
   put(thread,"time",clock.getText().toString().trim());put(person,"facts",profile.getText().toString().trim());
   if(save()){String draft=input.getText().toString();d.dismiss();open(person,thread);input.setText(draft);}
  }),20);
  add(l,button("Назад",v->d.dismiss()),10);d.show();
 }
 void page(int end){
  feed.removeAllViews();
  if(end>20)add(feed,button("← Раньше",v->page(end-20)),6);
  add(feed,txt(person.optString("desc"),14,muted),10);
  for(String[] pair:history.page(id(),end,20)){
   if(!pair[2].isEmpty()){
    TextView stamp=txt(pair[2],12,muted);stamp.setGravity(Gravity.CENTER);add(feed,stamp,13);
   }
   bubble(pair[0],true);bubble(pair[1],false);
  }
  int last=history.count(id());
  if(end<last){
   add(feed,button("Позже →",v->page(Math.min(last,end+20))),12);
   add(feed,button("К новым сообщениям",v->page(last)),8);
  }
  bottom();
 }
 void open(JSONObject p,JSONObject c){
  person=p;thread=c;screen(2,p.optString("name"));
  StringBuilder names=new StringBuilder();
  for(JSONObject actor:cast()){
   if(names.length()>0)names.append(" · ");names.append(actor.optString("name"));
  }
  TextView mem=txt("Память и роли  ›  "+names,15,accent);pad(mem,0,10);
  mem.setOnClickListener(v->settings());root.addView(mem,1,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
  page(history.count(id()));
  status=txt("piwa-nano  •  Офлайн",13,muted);add(root,status,6);
  LinearLayout row=line(true);input=field("Сообщение",550);input.setMaxLines(4);weight(row,input);
  send=button("↑",v->{if(busy){stop=true;return;}submit();});send.setContentDescription("Отправить или остановить");send.setTextSize(23);pad(send,0,0);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(50),dp(50));lp.leftMargin=dp(8);row.addView(send,lp);add(root,row,8);bottom();
 }
 String prefix="";
 int act(String file,String ask,java.util.List<JSONObject> actors)throws IOException{
  String key=id();int total=history.count(key);
  java.util.List<String[]> recent=history.page(key,total,8);
  String scene=thread.optString("time");
  long now=System.currentTimeMillis();
  long[] range=scene.isEmpty()?Recall.dayRange(ask,now):null;
  String recalled=history.recall(key,ask,total-recent.size(),range);
  long last=recent.isEmpty()?0L:Long.parseLong(recent.get(recent.size()-1)[3]);
  String clock=Recall.clock(now,last,scene);
  final String timeInfo=clock;
  if(Recall.timeQuery(ask))runOnUiThread(()->{
   TextView stamp=txt(timeInfo,13,accent);pad(stamp,0,4);feed.addView(stamp,Math.max(0,feed.getChildCount()-1));
  });
  String memo=thread.optString("memo");
  if(!memo.isEmpty())clock+="\nСюжет: "+memo;
  java.util.List<String> names=new java.util.ArrayList<>();
  for(JSONObject a:actors)names.add(a.optString("name"));
  int speed=0;
  for(JSONObject actor:actors){
   if(stop)break;
   String name=actor.optString("name");String[] info={name,actor.optString("desc"),actor.optString("facts")};
   String preceding=prefix;
   prefix+=actors.size()>1?name+": ":"";
   String part="";
   for(int attempt=0;attempt<2&&!stop;attempt++){
    buffer=new ByteArrayOutputStream();
    for(int skip=attempt==0?0:recent.size();skip<=recent.size()+1;skip++){
     String input=Recall.scene(system,info,names,clock,recalled,recent,skip,ask,preceding);
     speed=runModel(file,input.getBytes(StandardCharsets.UTF_8));
     if(speed!=-2||stop)break;
    }
    String raw=new String(buffer.toByteArray(),StandardCharsets.UTF_8);
    part=Recall.part(raw,names,name);
    if(speed<0||stop||recent.isEmpty()||!Recall.duplicate(part,recent,preceding,name))break;
   }
   if(speed<0||part.isEmpty()){prefix=preceding;if(!stop&&speed>=0)speed=-5;break;}
   prefix+=part+"\n";
  }
  return speed;
 }

 void submit(){
  String s=input.getText().toString().trim();if(s.isEmpty())return;
  input.setText("");busy=true;stop=false;send.setText("■");plus.setEnabled(false);
  prefix="";page(history.count(id()));bubble(s,true);answer=bubble("…",false);bottom();
  status.setText("Загрузка piwa-nano…");java.util.List<JSONObject> actors=cast();
  worker.execute(()->{
   int rate=-1;String error="Не удалось запустить piwa-nano";
   try{
    System.loadLibrary("piwa");
    File dst=weights();
    runOnUiThread(()->status.setText("piwa-nano  •  Читает контекст…"));
    rate=act(dst.getPath(),s,actors);
    if(rate==-2)error="Сократи описание или сообщение";
    if(rate==-5)error="Пустая реплика персонажа";

   }catch(IOException e){error="Ошибка чтения модели";}
    catch(RuntimeException e){error="Ошибка генерации";}
    catch(UnsatisfiedLinkError e){error="Не удалось загрузить библиотеку ARM64";}
   String reply=prefix.trim();
   boolean stored=false;
   if(!reply.isEmpty()){
    try{history.append(id(),s,reply);stored=true;}catch(RuntimeException e){error="Не удалось записать историю";rate=-1;}
   }
   final boolean saved=stored;
   final String result=rate<0?error:stop?"Остановлено":reply.isEmpty()?"Пустой ответ. Попробуй ещё раз":"piwa-nano  •  "+rate+" ток/с";
   runOnUiThread(()->{
    if(isDestroyed())return;
    if(reply.isEmpty()){open(person,thread);input.setText(s);}
    else{answer.setText(reply);if(!saved)input.setText(s);}
    status.setText(result);busy=false;send.setText("↑");plus.setEnabled(true);bottom();
   });
  });
 }
 public boolean piece(byte[] bytes){
  if(stop)return false;
  if(bytes.length>0){
   buffer.write(bytes,0,bytes.length);
   String text=prefix+new String(buffer.toByteArray(),StandardCharsets.UTF_8);
   if(!text.endsWith("\ufffd"))runOnUiThread(()->{answer.setText(text.trim());status.setText("piwa-nano  •  Печатает…");bottom();});
  }
  return true;
 }
 public void onBackPressed(){if(busy)stop=true;else if(page==3)finish();else if(page!=0)home();else super.onBackPressed();}
 protected void onDestroy(){stop=true;super.onDestroy();}
}
