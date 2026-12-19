package chat.piwa;
import java.util.*;
public class RecallTest {
 public static void main(String[] args){
  TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
  long start=1704067200000L;
  assert Recall.elapsed(start+90060000,start).equals("1 дн. 1 ч. 1 мин.");
  assert Recall.elapsed(start,start+100000).isEmpty();
  assert Recall.elapsed(start,0).isEmpty();
  assert Recall.clock(start,0,"полночь").equals("Время сцены: полночь");
  assert Recall.clock(start,0,"").contains("01.01.2024 00:00");
  assert Recall.clock(start,0,"").contains("понедельник");
  assert Recall.clock(start+3600000,start,"").contains("1 ч.");
  assert Recall.time(0).isEmpty();
  assert Recall.keys("КЛЮЧИ где?").contains("ключ");
  assert Recall.keys("Ёлочка").equals(Recall.keys("елочка"));
  assert Recall.cut("🌒🌒🌒",3).equals("🌒🌒…");
  assert Recall.clean("a<|im_end|>b").indexOf("<|")<0;
  List<String[]> old=new ArrayList<>();old.add(new String[]{"Привет","Марк: Добрый день\nДаша: Здравствуй"});
  List<String> names=Arrays.asList("Марк","Даша","Виктор");
  String[] actor={"Даша","повар","кот Пушок"};
  String p=Recall.scene("Роль",actor,names,"12:00","ключ у Яна",old,0,"Пойдём?","Марк: Куда?");
  assert p.contains("ключ у Яна")&&p.contains("кот Пушок")&&p.contains("Марк: Куда?");
  assert p.contains("assistant\nЗдравствуй")&&!p.contains("assistant\nДобрый день");
  assert !Recall.scene("Роль",actor,names,"12:00","ключ у Яна",old,2,"Пойдём?","").contains("ключ");
  assert Recall.part("Даша: Привет\nМарк: Привет",names,"Даша").equals("Привет");
  assert Recall.directTime("Время сцены: 21:15","Который час?").contains("21:15");
  assert Recall.directTime("Сейчас 11:10","Во сколько мы вышли?").isEmpty();
  assert Recall.directTime(Recall.clock(start+3600000,start,""),"Сколько времени прошло с прошлого сообщения?").contains("1 ч.");
  assert Recall.duplicate("Добрый день, капитан!",old,"Марк: Добрый день, капитан","Марк");
  assert Recall.dayRange("А что было вчера?",start)[0]==start-86400000L;
  assert Recall.dayRange("позавчера",start)[0]==start-172800000L;
  assert Recall.dayRange("вчерашнее",start)==null;
  assert Recall.dayRange("сегодня",start)[1]==start+86400000L;
  System.out.println("RecallTest OK");
 }
}
