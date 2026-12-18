import subprocess,re
system=open('prompt.txt').read().strip()
proc=subprocess.Popen(['./bench'],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
def chat(parts):
 prompt='<|im_start|>system|'+system+' '+parts[0]+'<|im_end|>|'
 for i,x in enumerate(parts[1:]):
  prompt+='<|im_start|>'+['user','assistant'][i%2]+'|'+x.replace('|',' ').replace('\n',' ')+'<|im_end|>|'
 prompt+='<|im_start|>assistant|<think>||</think>||'
 print(prompt.replace('<|im_start|>','STARTTOK').replace('<|im_end|>','ENDTOK').replace('|','~').replace('STARTTOK','<|im_start|>').replace('ENDTOK','<|im_end|>'),file=proc.stdin,flush=True)
 answer=''
 while True:
  s=proc.stdout.readline()
  if not s:raise RuntimeError('llama error')
  answer+=s
  if re.search(r' \[-?\d+\]\n$',answer):break
 answer=answer.rsplit(' [',1)[0].strip()
 print('> '+parts[-1]+'\n'+answer+'\n',flush=True)
 return answer
for line in open('tests.txt'):
 p=line.strip().split('|');print(p[0]);chat(p)
for p,turns in [
 ('Маша, остроумная школьница. Вы готовите спектакль.', ['Сцену в актовом зале закрыли.','Я нашёл ключ, но завуч рядом.','Давай сначала у неё спросим.','Какой зал мы хотим открыть?']),
 ('Антон, взрослый фотограф. Разговаривает с девушкой, с которой давно встречается.', ['Мы редко видимся в последнее время.','Мне грустно, что ты пропустил мой концерт.','Давай в воскресенье сходим на выставку.','На какой день у нас планы?'])]:
 print(p);parts=[p];answers=[]
 for turn in turns:
  parts.append(turn);reply=chat(parts);parts.append(reply);answers.append(reply)
 print('Дословных повторов',len(answers)-len(set(answers)))
proc.stdin.close()
