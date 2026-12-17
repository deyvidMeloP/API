const fs=require('fs'),assert=require('node:assert/strict'),path=require('path');
const root=__dirname,manifest=JSON.parse(fs.readFileSync(path.join(root,'products-manifest.json'))),records=JSON.parse(fs.readFileSync(path.join(root,'records.json'))),galleryFamilies=new Set(['cpu','gpu','motherboard','notebook']),selected=new Set();
for(const family of galleryFamilies)for(const p of manifest.products.filter(p=>p.family===family&&p.published&&p.stock>0).slice(0,3))selected.add(p.id);
const mappings=manifest.products.map(p=>({productId:p.id,primary:'/assets/catalog-population/'+p.family+'.webp',gallery:selected.has(p.id)?['/assets/catalog-population/'+p.family+'.webp','/assets/catalog-population/'+p.family+'-detail.webp']:[]}));
for(const m of mappings){const images=records.product_image.filter(i=>i.product_id===m.productId),primary=images.filter(i=>i.is_primary);assert.equal(primary.length,1);assert.equal(primary[0].url,m.primary);assert.deepEqual(images.filter(i=>i.source==='COLLECTION').sort((a,b)=>a.display_order-b.display_order).map(i=>i.url),m.gallery);}
if(process.argv[2])fs.writeFileSync(path.resolve(process.argv[2]),JSON.stringify(mappings,null,2)+'\n');
console.log(JSON.stringify({passed:true,products:mappings.length,mainFiles:new Set(mappings.map(x=>x.primary)).size,galleries:selected.size}));
