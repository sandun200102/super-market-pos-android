(()=>{
 let queued=false;
 function update(){queued=false;document.querySelectorAll('#content table,dialog table').forEach(t=>{const heads=Array.from(t.tHead?.rows[0]?.cells||[]).map(c=>c.textContent.trim());if(!heads.length)return;t.classList.add('responsive-table');for(const body of t.tBodies)for(const row of body.rows){let i=0;for(const cell of row.cells){const name=cell.colSpan>1?'':heads[i]||'';if(cell.dataset.label!==name)cell.dataset.label=name;i+=cell.colSpan;}}});}
 new MutationObserver(()=>{if(!queued){queued=true;requestAnimationFrame(update)}}).observe(document.body,{childList:true,subtree:true,characterData:true});update();
})();
