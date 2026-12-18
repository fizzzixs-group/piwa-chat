import sys,subprocess,re,json
system=open(sys.argv[1]).read().strip()
seed=sys.argv[2] if len(sys.argv)>2 else '42'
proc=subprocess.Popen(['./bench'],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
def answer(fields):
 text='<|im_start|>system~'+system+' '+fields[0]+'<|im_end|>~'
 for i,s in enumerate(fields[1:]):text+='<|im_start|>'+['user','assistant'][i%2]+'~'+s.replace('\n','~')+'<|im_end|>~'
 print(text+'<|im_start|>assistant~<think>~~</think>~~',file=proc.stdin,flush=True)
 out=''
 while True:
  part=proc.stdout.readline()
  if not part:raise Exception('engine')
  out+=part
  if re.search(r' \[-?\d+\]\n$',out):break
 return out.rsplit(' [',1)[0].strip()
fields=[open('cases').readline().split('|')[0]+' Дома у тебя кот Персик. На улице дождь.']
for t in ['*сижу за партой*','*Сажусь рядом* Привет, чего такая кислая?', 'Как зовут твоего кота?', 'Слушай, я забыл зонтик. Какая погода за окном?', 'А какой у нас урок?', 'Напомни, как зовут кота?']:
 fields.append(t)
 reply=answer(fields)
 print(t,reply,sep='\n',end='\n\n',flush=True)
 fields.append(reply)
proc.stdin.close()
