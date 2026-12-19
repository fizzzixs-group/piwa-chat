import sys
sys.path.insert(0,'/tmp/llama.cpp-b6000')
import torch,gguf
import convert_hf_to_gguf as c
torch.set_num_threads(2)
delta=torch.load('continued-1.pt',map_location='cpu',weights_only=True)
old=c.Qwen3Model.get_tensors
def tensors(self):
 for name,x in old(self):
  if name=='lm_head.weight':continue
  key=name.removesuffix('weight')
  if key+'a.weight' in delta:
   x=x.float()+(delta[key+'b.weight']@delta[key+'a.weight'])
  yield name,x
c.Qwen3Model.get_tensors=tensors
c.Qwen3Model.set_vocab=c.Qwen3Model._set_vocab_gpt2
def quant(self,name,new,bid,dims):
 if False:return gguf.GGMLQuantizationType.Q4_0
 return False
c.Qwen3Model.tensor_force_quant=quant
sys.argv=['convert','q','--outfile',sys.argv[1],'--outtype','q8_0','--no-lazy']
c.main()
