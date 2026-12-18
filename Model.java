package chat.piwa;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

final class Model {
 static final long SIZE=639446656L;
 static final String HASH="1e7337059cffb6b5499d878a17c0f77b1c91c5f8778e3df72644281b8541c331";
 static final String URL_MODEL="https://github.com/fizzzixs-group/piwa-chat/releases/download/model-v0.2/piwa-mini.gguf";
 interface Progress { void update(int percent) throws IOException; }
 static boolean valid(File file) throws IOException {
  if(file.length()!=SIZE)return false;
  MessageDigest d;
  try{d=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
  byte[] buf=new byte[262144];
  try(InputStream in=new FileInputStream(file)){
   int n;while((n=in.read(buf))!=-1)d.update(buf,0,n);
  }
  StringBuilder hex=new StringBuilder();
  for(byte b:d.digest())hex.append(String.format(Locale.US,"%02x",b&255));
  return HASH.contentEquals(hex);
 }
 static void install(File tmp,File dst,Progress p)throws IOException{
  p.update(100);
  if(!valid(tmp)){
   tmp.delete();throw new IOException("Файл повреждён. Повтори загрузку.");
  }
  if(!tmp.renameTo(dst))throw new IOException("Ошибка сохранения модели");
 }
 static void download(File dst,Progress progress)throws IOException{
  File tmp=new File(dst.getParentFile(),"piwa-mini.part");
  long pos=tmp.length();
  if(pos==SIZE){install(tmp,dst,progress);return;}
  if(pos>SIZE)pos=0;
  if(dst.getParentFile().getUsableSpace()<SIZE-pos+16000000)throw new IOException("Освободи место для модели");
  URL url=new URL(URL_MODEL);
  for(int i=0;i<8;i++){
   if(!"https".equals(url.getProtocol()))throw new IOException("Небезопасный адрес");
   HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
   try{
    c.setInstanceFollowRedirects(false);
    c.setConnectTimeout(20000);c.setReadTimeout(30000);
    c.setRequestProperty("Accept-Encoding","identity");
    if(pos>0)c.setRequestProperty("Range","bytes="+pos+"-");
    int code=c.getResponseCode();
    if(code>=300&&code<400&&c.getHeaderField("Location")!=null){
     url=new URL(url,c.getHeaderField("Location"));continue;
    }
    if(code==200)pos=0;
    else if(code!=206||!("bytes "+pos+"-"+(SIZE-1)+"/"+SIZE).equals(c.getHeaderField("Content-Range")))
     throw new IOException("GitHub вернул код "+code+". Попробуй позже.");
    try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(tmp,pos>0)){
     byte[] buf=new byte[131072];int n;
     while((n=in.read(buf))!=-1){
      pos+=n;
      if(pos>SIZE)throw new IOException("Неверный размер файла");
      out.write(buf,0,n);progress.update((int)(pos*100/SIZE));
     }
    }
    if(pos<SIZE)throw new IOException("Загрузка прервана. Нажми «Продолжить».");
    install(tmp,dst,progress);return;
   }finally{c.disconnect();}
  }
  throw new IOException("Слишком много перенаправлений");
 }
}
