from base import *
from torch import nn
import random
class LoRA(nn.Module):
 def __init__(self,w):
  super().__init__()
  self.w=w
  self.a=nn.Linear(w.in_features,8,bias=False)
  self.b=nn.Linear(8,w.out_features,bias=False)
  nn.init.zeros_(self.b.weight)
 def forward(self,x):
  return self.w(x)+self.b(self.a(x.float())).to(x.dtype)*2
net=model.model
cut=20
def layers(h,blocks):
 pos=torch.arange(h.size(1)).unsqueeze(0)
 rotary=net.rotary_emb(h,pos)
 for block in blocks:
  h=block(h,position_embeddings=rotary,position_ids=pos,use_cache=False)[0]
 return h
for block in net.layers[cut:]:
 for k in ['q_proj','v_proj','o_proj']:
  setattr(block.self_attn,k,LoRA(getattr(block.self_attn,k)))
params={k:p for k,p in model.named_parameters() if p.requires_grad}
print('training',sum(p.numel() for p in params.values()))
opt=torch.optim.AdamW(params.values(),lr=.00045)
samples=[]
for line in open('rp.txt'):
 fields=line.strip().split('|')
 p=prompt(fields[:-1])
 y=tok.encode(fields[-1],add_special_tokens=False)+[151645]
 samples.append((p+y[:-1],y))
samples.sort(key=lambda x:len(x[0]))
cache=[]
for i in range(0,len(samples),3):
 batch=samples[i:i+3]
 ids=nn.utils.rnn.pad_sequence([torch.tensor(x) for x,y in batch],batch_first=True)
 h=layers(net.embed_tokens(ids),net.layers[:cut])
 cache.append((h,[(len(x)-len(y),len(x)) for x,y in batch],torch.tensor(sum([y for x,y in batch],[]))))
 print('cache',i,round(time.time()))
random.seed(43)
for epoch in range(3):
 random.shuffle(cache)
 losses=[]
 for h,slices,tgt in cache:
  z=layers(h,net.layers[cut:])
  z=torch.cat([z[i,l:r] for i,(l,r) in enumerate(slices)])
  logits=model.lm_head(net.norm(z)).float()
  loss=nn.functional.cross_entropy(logits,tgt)
  opt.zero_grad();loss.backward()
  nn.utils.clip_grad_norm_(list(params.values()),1.)
  opt.step()
  losses.append(loss.item())
  print(epoch,len(losses),round(loss.item(),3),round(time.time()))
 torch.save({k:p.detach() for k,p in params.items()},'piwa-mini-%d.pt'%(epoch+1))
 print('mean',sum(losses)/len(losses))
test('after')
