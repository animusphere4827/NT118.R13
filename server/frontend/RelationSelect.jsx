import React,{useEffect,useState} from 'react';
import {api} from './api.js';

const caption = row=>row.word||row.title||row.prompt || row.name || row.full_name || row.front_text || row.question_text || '#'+row.id;

export function RelationSelect({field,value,onChange}) {
  const [rows,setRows] = useState([]);
  const [loading,setLoading] = useState(true);
  const [error,setError] = useState('');
  const filterKey = JSON.stringify(field.filters || {});

  useEffect(()=>{
    let live = true;
    setRows([]);
    setLoading(true);
    setError('');

    async function load() {
      try {
        const records = new Map();
        const params = new URLSearchParams({limit:'100'});
        for (const [key,filter] of Object.entries(JSON.parse(filterKey))) {
          if (filter !== undefined && filter !== null && filter !== '') params.set(key,String(filter));
        }
        let page = 1;
        let result;
        do {
          params.set('page',String(page));
          result = await api('/admin/'+field.resource+'?'+params);
          if (!live) return;
          for (const row of result.rows) records.set(row.id,row);
          page++;
        } while (result.rows.length > 0 && (page-1)*100 < result.total);

        if (value && !records.has(value)) {
          const selected = await api('/admin/'+field.resource+'/'+value);
          if (!live) return;
          records.set(selected.id,selected);
        }
        setRows([...records.values()]);
      } catch (error) {
        if (live) setError(error.message);
      } finally {
        if (live) setLoading(false);
      }
    }

    load();
    return ()=>{live=false;};
  },[field.resource,value,filterKey]);

  return <span className="relation-picker">
    <select aria-label={field.label} aria-busy={loading} disabled={loading || Boolean(error)} value={value ?? ''} required={!field.nullable} onChange={event=>onChange(event.target.value?Number(event.target.value):null)}>
      <option value="">{loading?'Đang tải…':field.placeholder||(field.nullable?'Không gắn liên kết':'Chọn mục')}</option>
      {rows.map(row=><option key={row.id} value={row.id}>#{row.id} · {caption(row).slice(0,100)}</option>)}
    </select>
    {error&&<small role="alert">{error}</small>}
  </span>;
}
