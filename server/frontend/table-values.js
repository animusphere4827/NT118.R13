const attemptColumns=['id','user_id','content_title','status','correct_count','total_questions','accuracy','submitted_at'];
const answerColumns=['id','attempt_id','question_id','position','selected_label','is_correct'];
export const historyColumns={
  practice_attempts:attemptColumns,
  mock_test_attempts:attemptColumns,
  practice_answers:answerColumns,
  mock_test_answers:answerColumns
};
const types={FILL_BLANK:'Điền khuyết',MATCH:'Nối cặp',ORDER:'Sắp xếp câu'};
const dateFormat=new Intl.DateTimeFormat('vi-VN',{
  timeZone:'Asia/Ho_Chi_Minh',day:'2-digit',month:'2-digit',year:'numeric',
  hour:'2-digit',minute:'2-digit',hourCycle:'h23'
});
function display(value) {
  if(value===null||value===undefined)return '—';
  if(typeof value==='boolean')return value?'Có':'Không';
  if(Array.isArray(value))return value.length?value.length+' mục':'Chưa có';
  if(typeof value==='object')return 'Có dữ liệu · Bấm Xem để xem chi tiết';
  return String(value);
}
function resultSummary(value) {
  if(!value||typeof value!=='object'||Array.isArray(value))return display(value);
  const parts=[];
  if(value.correct_count!=null&&value.total_questions!=null)parts.push(value.correct_count+'/'+value.total_questions+' câu đúng');
  if(value.accuracy!=null)parts.push(value.accuracy+'%');
  const groups=value.by_part??value.by_type;
  if(Array.isArray(groups))for(const group of groups) {
    if(!group||typeof group!=='object')continue;
    const total=group.total_questions??group.total;
    if(!(total>0))continue;
    const name=group.part_id!=null?'Part '+group.part_id:(Object.hasOwn(types,group.type)?types[group.type]:'Dạng câu');
    parts.push(name+': '+(group.correct_count??group.correct??0)+'/'+total);
  }
  return parts.length?parts.join(' · '):'Chưa có kết quả';
}
export function cellValue(column,value) {
  if(column==='result')return resultSummary(value);
  if(value===null||value===undefined)return column==='is_correct'?'Chưa chấm':'—';
  if(column==='is_correct')return value?'Đúng':'Sai';
  if(column==='test_format')return value==='FULL'?'Đề đầy đủ':value==='MINI'?'Đề mini':display(value);
  if(column==='time_limit')return value/60+' phút';
  if(column==='accuracy')return value+'%';
  if(column.endsWith('_at')) {
    const date=new Date(value);
    if(!Number.isNaN(date.getTime()))return dateFormat.format(date)+' (UTC+7)';
  }
  return display(value);
}
