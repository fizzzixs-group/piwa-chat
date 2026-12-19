package chat.piwa;
import java.util.*;
import java.text.SimpleDateFormat;

final class Recall {
 static String clean(String s){
  return s.replace("<think>","").replace("</think>","").replace("<|","‹|");
 }
 static String cut(String s,int n){
  return s.length()<=n?s:s.substring(0,s.offsetByCodePoints(0,Math.min(n-1,s.codePointCount(0,s.length()))))+"…";
 }
 static final Set<String> skip=new HashSet<>(Arrays.asList("тебя","меня","было","были","есть","будет","помнишь","почему","какой","какая","какие","скажи","напомни","тогда","когда","куда","кого","чего","этот","только","теперь","просто","тоже","очень","больше","тебе","еще","твой","наша","твое","твоя","твоего","сейчас","пожалуйста"));
 static Set<String> keys(String s){
  Set<String> result=new LinkedHashSet<>();
  for(String w:s.toLowerCase(Locale.ROOT).replace('ё','е').split("[^\\p{L}\\p{N}]+")){
   if(w.length()<3||skip.contains(w))continue;
   result.add(w.substring(0,Math.min(w.length(),4)));
   if(w.length()>=6)result.add(w.substring(0,6));
   if(result.size()==128)break;
  }
  return result;
 }
 static long[] dayRange(String ask,long now){
  List<String> words=Arrays.asList(ask.toLowerCase(Locale.ROOT).split("[^а-яё]+"));
  int offset=words.contains("позавчера")?-2:words.contains("вчера")?-1:words.contains("сегодня")?0:1;
  if(offset>0)return null;
  Calendar cal=Calendar.getInstance();
  cal.setTimeInMillis(now);
  cal.add(Calendar.DATE,offset);cal.set(Calendar.HOUR_OF_DAY,0);
  cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  long start=cal.getTimeInMillis();
  cal.add(Calendar.DATE,1);
  return new long[]{start,cal.getTimeInMillis()};
 }
 static String elapsed(long now,long then){
  if(then<=0||then>now)return "";
  long minutes=(now-then)/60000;
  if(minutes==0)return "меньше минуты";
  long days=minutes/1440,hours=minutes/60%24;
  return ((days>0?days+" дн. ":"")+(hours>0?hours+" ч. ":"")+(minutes%60>0?minutes%60+" мин.":"")).trim();
 }
 static String clock(long now,long last,String scene){
  if(!scene.isEmpty())return "Время сцены: "+scene;
  Calendar date=Calendar.getInstance();date.setTimeInMillis(now);
  int hour=date.get(Calendar.HOUR_OF_DAY);
  String day=hour<5?"ночь":hour<12?"утро":hour<18?"день":hour<23?"вечер":"ночь";
  String t="Сейчас "+time(now)+", "+new SimpleDateFormat("EEEE",Locale.forLanguageTag("ru")).format(new Date(now))+", "+day+".";
  String passed=elapsed(now,last);
  return t+(passed.isEmpty()?"":" С прошлого ответа прошло "+passed+".");
 }
 static String time(long stamp){
  return stamp==0?"":new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.ROOT).format(new Date(stamp));
 }
 static String turn(String who,String text){
  return "<|im_start|>"+who+"\n"+clean(text)+"<|im_end|>\n";
 }
 static String norm(String text){
  return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");
 }
 static boolean duplicate(String part,List<String[]> recent,String said,String name){
  String key=norm(part);
  if(key.length()<12)return false;
  String previous=recent.isEmpty()?"":recent.get(recent.size()-1)[1];
  for(String row:(previous+"\n"+said).split("\n")){
   if(row.startsWith(name+": "))row=row.substring(name.length()+2);
   if(norm(row).equals(key))return true;
  }
  return false;
 }
 static boolean timeQuery(String ask){
  return ask.toLowerCase(Locale.ROOT).matches("(?s).*(сколько.{0,18}(врем|час|минут|прошло)|который час|во сколько|на часах|како[ей].{0,8}(врем|число|день)|какая дата|сейчас (утро|день|ночь|вечер)).*");
 }
 // Only unambiguous clock and last-message queries can drop narrative history.
 static String directTime(String clock,String ask){
  String q=ask.toLowerCase(Locale.ROOT).replaceAll("[?!.…]+$","").trim();
  String info=clock.split("\n",2)[0];
  if(q.matches("(сколько (сейчас )?времени|который (сейчас )?час|что (сейчас )?на часах|какое сейчас время)")){
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\b(?:[01]?\\d|2[0-3]):[0-5]\\d\\b").matcher(info);
   if(m.find())return "На часах "+m.group()+". Скажи точное время.";
  }
  if(q.matches("сколько (времени )?прошло (с|после) (прошлого|последнего|предыдущего) (сообщения|ответа|хода)")){
   String marker="С прошлого ответа прошло ";
   int where=info.indexOf(marker);
   if(where>=0)return "Таймер показывает "+info.substring(where+marker.length()).replace("..",".")+" Назови интервал.";
  }
  return "";
 }
 static String hint(String clock,String ask,String recalled){
  if(timeQuery(ask))return clock.split("\n",2)[0]+"\n";
  if(recalled.trim().isEmpty())return "";
  StringBuilder facts=new StringBuilder();
  for(String line:recalled.split("\n")){
   int start=line.indexOf("игрок: ");
   if(start>=0)facts.append(line.substring(start+7).split(" Ответ:",2)[0]).append(" ");
  }
  return facts.length()>0?"Из памяти: "+facts.toString().trim()+"\n":"";
 }
 static String scene(String system,String[] actor,List<String> names,String clock,String recalled,List<String[]> recent,int skip,String ask,String said){
  String name=actor[0],role=name+", "+actor[1];
  String time=directTime(clock,ask);
  if(!time.isEmpty()){
   return turn("system",system+" "+name+", "+actor[1].split("[,.!;\\n]",2)[0]+".")
    +turn("user",ask+" "+time)+"<|im_start|>assistant\n<think>\n\n</think>\n\n";
  }
  if(!actor[2].isEmpty())role+=". Память: "+actor[2];
  if(names.size()>1){
   List<String> others=new ArrayList<>(names);others.remove(name);
   role+=". Рядом "+String.join(", ",others)+". Говори только за "+name+".";
   if(!said.isEmpty())clock+="\nУже сказано:\n"+cut(said,400);
  }
  StringBuilder b=new StringBuilder(turn("system",system+" "+role+"\n"+clock+(skip<=recent.size()?recalled:"")));
  for(int i=skip;i<recent.size();i++){
   String[] t=recent.get(i);
   String mine="",other="";
   if(names.size()>1){
    for(String line:t[1].split("\n")){
     if(line.startsWith(name+": "))mine=line.substring(name.length()+2);
     else other+="\n"+line;
    }
   }else mine=t[1];
   if(!mine.isEmpty())b.append(turn("user",t[0]+other)).append(turn("assistant",mine));
   else b.append(turn("user",t[0]+other));
  }
  String cue=skip<=recent.size()?hint(clock,ask,recalled):"";
  return b.append(turn("user",cue+ask)).append("<|im_start|>assistant\n<think>\n\n</think>\n\n").toString();
 }
 static String part(String text,List<String> names,String name){
  String result=text.trim();
  if(names.size()>1){
   if(result.startsWith(name+":"))result=result.substring(name.length()+1).trim();
   for(String n:names){
    int i=result.indexOf("\n"+n+":");if(i>=0)result=result.substring(0,i);
   }
  }
  return result.trim();
 }
}
