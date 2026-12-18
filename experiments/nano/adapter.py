"""Export a LoRA update relative to the already-quantized piwa-mini model."""
import gguf,torch,sys
old=torch.load('piwa-mini-1.pt',weights_only=True,map_location='cpu')
new=torch.load(sys.argv[1],weights_only=True,map_location='cpu')
scale=float(sys.argv[3]) if len(sys.argv)>3 else 1.
w=gguf.GGUFWriter(sys.argv[2],'qwen3')
w.add_type(gguf.GGUFType.ADAPTER)
w.add_string(gguf.Keys.Adapter.TYPE,'lora')
w.add_float32(gguf.Keys.Adapter.LORA_ALPHA,32.)
w.add_name('piwa-nano')
for i in range(20,28):
 for src,dst in [('q','q'),('v','v'),('o','output')]:
  for part in 'ab':
   key=f'model.layers.{i}.self_attn.{src}_proj.{part}.weight'
   x=torch.cat([new[key]*(scale if part=='b' else 1.),old[key]*(-1 if part=='b' else 1)],dim=0 if part=='a' else 1)
   w.add_tensor(f'blk.{i}.attn_{dst}.weight.lora_{part}',x.half().numpy())
w.write_header_to_file();w.write_kv_data_to_file();w.write_tensors_to_file();w.close()
