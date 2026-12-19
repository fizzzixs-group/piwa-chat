package chat.piwa;
import java.util.*;
import java.nio.file.*;
import java.io.*;
class SceneTest {
 static BufferedReader reader;
 static PrintWriter writer;
 static String system;
 static void play(String[][] actors,String clock,String recall,String... asks)throws Exception{
  List<String> names=new ArrayList<>();
  for(String[] a:actors)names.add(a[0]);
  List<String[]> recent=new ArrayList<>();
  for(String ask:asks){
   String said="";
   System.out.println("Игрок: "+ask);
   for(String[] a:actors){
    String part="";
    for(int attempt=0;attempt<2;attempt++){
    String prompt=Recall.scene(system,a,names,clock,recall,recent,attempt==0?0:recent.size(),ask,said);
    writer.println(prompt.replace('\n','~'));
    String answer="",line;
    do{
     line=reader.readLine();if(line==null)throw new IOException();
     answer+=line+"\n";
    }while(!line.matches(".* \\[-?[0-9]+\\]$"));
    part=Recall.part(answer.substring(0,answer.lastIndexOf(" [")),names,a[0]);
    if(recent.isEmpty()||!Recall.duplicate(part,recent,said,a[0]))break;
    }
    if(part.isEmpty())throw new AssertionError("empty");
    System.out.println(a[0]+": "+part);
    said+=(names.size()>1?a[0]+": ":"")+part+"\n";
   }
   recent.add(new String[]{ask,said.trim()});
  }
 }
 public static void main(String[] args)throws Exception{
  system=Files.readAllLines(Paths.get("prompt.txt")).get(0);
  Process proc=new ProcessBuilder("./bench").redirectError(ProcessBuilder.Redirect.INHERIT).start();
  reader=new BufferedReader(new InputStreamReader(proc.getInputStream()));
  writer=new PrintWriter(proc.getOutputStream(),true);
  String[] captain={"Марк","капитан корабля, командует экипажем","корабль называется Ветер"};
  String[] cook={"Даша","повар, готовит суп",""};
  String[] doctor={"Виктор","врач, лечит людей",""};
  if(args.length==0)play(new String[][]{captain,cook},"Время сцены: 07:30","","Кем вы работаете на корабле?","Что каждый из вас сейчас делает?");
  if(args.length==0)play(new String[][]{captain,cook,doctor},"Время сцены: 12:00","","Назовите свою профессию.","Как тебя зовут и что ты умеешь?");
  play(new String[][]{captain},"Время сцены: 21:15","","Сколько сейчас времени?","Как называется корабль?");
  play(new String[][]{doctor},"Сейчас 01.05.2026 10:00","\nРанее 30.04.2026 15:10 игрок: Ключ от склада у Лизы. Ответ: Хорошо.","У кого ключ от склада?");
  play(new String[][]{cook},"Сейчас 12.06.2026 16:40, пятница, день. С прошлого ответа прошло 1 ч.","","Сколько времени прошло с прошлого сообщения?");
  writer.close();if(proc.waitFor()!=0)throw new AssertionError();
 }
}
