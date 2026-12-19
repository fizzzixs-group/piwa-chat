"""Exercise the actual SQL strings in History.java against file-backed SQLite."""
import sqlite3,tempfile,re
src=open('History.java').read()
def sql(prefix):
 return re.search('"('+re.escape(prefix)+'[^"]*)"',src)[1]
with tempfile.TemporaryDirectory() as d:
 path=d+'/stories.db'
 db=sqlite3.connect(path)
 for stmt in re.findall('"([A-Z]+ TABLE [^"]*)"',src):db.execute(stmt)
 def put(chat,n,ask,term):
  db.execute(sql('INSERT INTO turns'),(chat,n,ask,'ответ',0))
  db.execute(sql('INSERT INTO words'),(chat,term,n))
 with db:
  for i in range(1,10001):put('a',i,'Лиза' if i in (1,9,16) else 'диалог','ключ' if i in (1,9,16) else 'парк')
  put('b',9000,'Макс','ключ')
 db.close();db=sqlite3.connect(path)
 assert db.execute(sql('SELECT IFNULL'),('a',)).fetchone()==(10000,)
 assert len(db.execute(sql('SELECT ask,reply,stamp FROM turns WHERE'),('a','9980','10000')).fetchall())==20
 assert db.execute(sql('SELECT ask FROM'),('b',)).fetchone()==None
 query=re.search('String sql="(.+?)";',src)[1].replace('"+marks+"','?')
 assert db.execute(query,('a','9992','ключ','2')).fetchall()==[('Лиза','ответ',0)]*2
 assert db.execute(query,('a','8','ключ','2')).fetchall()==[('Лиза','ответ',0)]
 assert db.execute(query,('b','9992','ключ','2')).fetchall()==[('Макс','ответ',0)]
 try:
  with db:
   for t in ('words','turns'): db.execute(sql('DELETE FROM '+t),('a',))
   put('a',1,'a','парк');put('a',1,'b','парк')
 except sqlite3.IntegrityError:pass
 assert db.execute(sql('SELECT IFNULL'),('a',)).fetchone()==(10000,)
 print('SQLite: 10001 turns, pagination, reopening, recall, isolation, rollback OK')
