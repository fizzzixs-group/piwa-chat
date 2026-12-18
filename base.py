import torch,json,time
from transformers import AutoTokenizer,Qwen3ForCausalLM
torch.set_num_threads(2)
torch.manual_seed(21)
tok=AutoTokenizer.from_pretrained('q')
model=Qwen3ForCausalLM.from_pretrained('q',torch_dtype=torch.bfloat16).eval()
model.requires_grad_(False)
system=open('training-prompt.txt').read().strip()
def prompt(parts):
 msgs=[dict(role='system',content=system+' '+parts[0])]
 for i,s in enumerate(parts[1:]):msgs.append(dict(role=['user','assistant'][i%2],content=s))
 return tok.apply_chat_template(msgs,add_generation_prompt=True,enable_thinking=False)
@torch.no_grad()
def test(name):
 model.eval()
 with open(name+'.txt','w') as out:
  for line in open('tests.txt'):
   p=prompt(line.strip().split('|'))
   y=model.generate(torch.tensor([p]),attention_mask=torch.ones(1,len(p),dtype=torch.long),do_sample=False,max_new_tokens=40,pad_token_id=151643)
   print(line.strip(),tok.decode(y[0,len(p):],skip_special_tokens=True),sep='\n',file=out,flush=True)
if __name__=='__main__':test('before')
