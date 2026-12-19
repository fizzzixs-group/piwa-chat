package chat.piwa;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.cert.Certificate;
import javax.net.ssl.HttpsURLConnection;

class ModelTest {
 static File source;
 static class Fixture extends HttpsURLConnection {
  Fixture(URL u){super(u);}
  public String getCipherSuite(){return "";}
  public Certificate[] getLocalCertificates(){return null;}
  public Certificate[] getServerCertificates(){return null;}
  public void disconnect(){}
  public void connect(){}
  public boolean usingProxy(){return false;}
  public int getResponseCode(){return url.getHost().equals("github.com")?302:206;}
  public String getHeaderField(String key){
   if(key.equals("Location"))return "https://fixture.invalid/model";
   if(!"bytes=639446640-".equals(getRequestProperty("Range")))throw new AssertionError();
   return "bytes 639446640-639446655/639446656";
  }
  public InputStream getInputStream()throws IOException{
   FileInputStream f=new FileInputStream(source);f.getChannel().position(Model.SIZE-16);return f;
  }
 }
 public static void main(String[]args)throws Exception{
  if(!Model.obsolete("piwa-mini-02.gguf")||!Model.obsolete("piwa-mini-02.gguf.nano")||
     Model.obsolete(Model.FILE)||Model.obsolete("people.json")||Model.obsolete("stories.db")||!Model.obsolete("piwa-nano-0.5.gguf"))throw new AssertionError();
  source=new File(args[0]);
  if(!Model.valid(source))throw new AssertionError();
  URL.setURLStreamHandlerFactory(protocol->new URLStreamHandler(){
   protected URLConnection openConnection(URL u){return new Fixture(u);}
  });
  Path dir=Files.createTempDirectory("model-test");
  File dst=dir.resolve("model").toFile(),tmp=dir.resolve(Model.PART).toFile();
  try{
   try(RandomAccessFile f=new RandomAccessFile(tmp,"rw")){f.setLength(Model.SIZE-16);}
   try{Model.download(dst,n->{});throw new AssertionError();}
   catch(IOException e){if(!e.getMessage().startsWith("Файл повреждён")||dst.exists()||tmp.exists())throw e;}
   System.out.println("SHA-256, redirect, resume and corrupt-file rejection passed");
  }finally{tmp.delete();dst.delete();Files.delete(dir);}
 }
}
