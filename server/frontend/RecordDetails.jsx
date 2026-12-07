import React from 'react';

const names={
  id:'Mã bản ghi',user_id:'Mã học viên',quiz_set_id:'Mã bộ quiz',attempt_id:'Mã lượt làm',question_id:'Mã câu hỏi',
  practice_set_id:'Mã bộ luyện',mock_test_id:'Mã đề thi',content_title:'Tên bài',status:'Trạng thái',
  total_questions:'Tổng số câu',correct_count:'Số câu đúng',accuracy:'Tỷ lệ đúng (%)',result:'Kết quả',
  by_type:'Kết quả theo dạng câu',by_part:'Kết quả theo Part',type:'Dạng câu',kind:'Loại bài',expired:'Nộp do hết giờ',
  started_at:'Bắt đầu',deadline_at:'Hạn nộp',submitted_at:'Nộp bài',answered_at:'Trả lời lúc',
  created_at:'Tạo lúc',updated_at:'Cập nhật lúc',published_at:'Xuất bản lúc',fetched_at:'Cập nhật từ nguồn lúc',
  position:'Thứ tự câu',is_correct:'Chấm đáp án',answer:'Học viên trả lời',selected_label:'Lựa chọn của học viên',
  source:'Nguồn',category:'Chuyên mục',guid:'Định danh nguồn',title:'Tiêu đề',summary:'Tóm tắt',url:'Bài viết gốc',
  image_url:'Ảnh minh họa',image_credit:'Nguồn ảnh',word_count:'Số từ',snapshot:'Nội dung lúc làm bài',
  prompt:'Yêu cầu',explanation:'Giải thích',question_text:'Câu hỏi',options:'Các lựa chọn',option_text:'Nội dung',
  label:'Lựa chọn',part_id:'Part',question_type:'Dạng câu hỏi',group_id:'Mã nhóm',passages:'Đoạn đọc',
  content:'Nội dung',translation_vi:'Bản dịch',payload:'Nội dung câu',solution:'Đáp án đúng',answers:'Đáp án được chấp nhận',
  tokens:'Mảnh câu',text:'Nội dung',order:'Thứ tự đúng',pairs:'Cặp nối',left:'Vế trái',right:'Vế phải',
  read_at:'Đọc lúc',completed_at:'Hoàn thành lúc',name:'Tên',full_name:'Họ tên',body:'Nội dung',
  progress_percent:'Tiến độ (%)',passed_count:'Số từ đã qua',total_words:'Tổng số từ',lesson_id:'Mã bài học',
  vocabulary_id:'Mã từ vựng',deck_id:'Mã bộ thẻ',front_text:'Mặt trước',back_text:'Mặt sau',data:'Thông tin liên quan',
  answer_version:'Phiên bản bài làm',score_note:'Ghi chú kết quả',part5_correct:'Part 5 đúng',part6_correct:'Part 6 đúng',part7_correct:'Part 7 đúng',marked_for_review:'Đánh dấu xem lại',revision:'Phiên bản câu hỏi',group_title:'Tên nhóm',group_instructions:'Hướng dẫn nhóm',group_part_id:'Part của nhóm',difficulty:'Độ khó',is_pinned:'Đã ghim',due_at:'Hạn ôn',last_reviewed_at:'Ôn lần cuối',interval_days:'Khoảng cách ôn (ngày)',ease_factor:'Hệ số ghi nhớ',repetitions:'Số lần ghi nhớ',lookup_count:'Số lần tra',keyword:'Từ khóa',first_looked_up_at:'Tra lần đầu',last_looked_up_at:'Tra gần nhất',words:'Các từ trong bài',note:'Ghi chú',ipa:'Phiên âm',example_sentence:'Câu ví dụ',cover_image_url:'Ảnh bìa',target_score:'Mục tiêu Reading',role:'Vai trò',email:'Email',completed:'Đã hoàn thành',
  action:'Thao tác',resource:'Loại dữ liệu',record_id:'Mã dữ liệu',is_read:'Đã đọc',is_favorite:'Yêu thích'
};
const enums={
  SUBMITTED:'Đã nộp',IN_PROGRESS:'Đang làm',FILL_BLANK:'Điền khuyết',MATCH:'Nối cặp',ORDER:'Sắp xếp câu',
  DRAFT:'Bản nháp',PUBLISHED:'Đã xuất bản',ACTIVE:'Hoạt động',LOCKED:'Đã khóa',DISABLED:'Vô hiệu hóa',
  EASY:'Dễ',MEDIUM:'Trung bình',HARD:'Khó',DETAIL:'Chi tiết',INFERENCE:'Suy luận',COLLOCATION:'Cụm từ',WORD_FORM:'Từ loại',VERB_TENSE:'Thì động từ',NEW:'Chưa học',LEARNING:'Đang học',MASTERED:'Đã ghi nhớ',CREATE:'Tạo mới',UPDATE:'Cập nhật',DELETE:'Xóa',BROADCAST:'Gửi thông báo',SYSTEM:'Hệ thống',STUDY_REMINDER:'Nhắc học',NEW_CONTENT:'Nội dung mới',RESULT:'Kết quả bài làm',ACHIEVEMENT:'Thành tựu',
  BUSINESS:'Kinh doanh',TECHNOLOGY:'Công nghệ',WORLD:'Thế giới',SCIENCE:'Khoa học',ENVIRONMENT:'Môi trường',TRAVEL:'Du lịch',
  quiz:'Quiz',mock:'Thi thử',practice:'Luyện tập',ADMIN:'Quản trị viên',STUDENT:'Học viên'
};
const hidden=new Set(['edit_version','password_hash','password','token','access_token','refresh_token']);
const label=key=>Object.hasOwn(names,key)?names[key]:key.replaceAll('_',' ');
const enumText=value=>Object.hasOwn(enums,value)?enums[value]:value;
const dateFormat=new Intl.DateTimeFormat('vi-VN',{
  timeZone:'Asia/Ho_Chi_Minh',day:'2-digit',month:'2-digit',year:'numeric',
  hour:'2-digit',minute:'2-digit',second:'2-digit',hourCycle:'h23'
});
function webUrl(value) {
  try {
    const url=new URL(value);
    return ['http:','https:'].includes(url.protocol)?url.href:null;
  } catch {return null;}
}
function Value({name,value}) {
  if(value===null || value===undefined)return <span>{name==='is_correct'?'Chưa chấm':'Chưa có'}</span>;
  if(typeof value==='boolean')return <span>{name==='is_correct'?(value?'Đúng':'Sai'):(value?'Có':'Không')}</span>;
  if(typeof value==='number')return <span>{value}</span>;
  if(typeof value==='object') {
    if(Array.isArray(value)) {
      if(!value.length)return <span>Chưa có</span>;
      if(['by_type','by_part'].includes(name)) {
        return <div className="table-scroll"><table><thead><tr>
          <th>{name==='by_type'?'Dạng câu':'Part'}</th><th>Tổng số câu</th><th>Số câu đúng</th><th>Tỷ lệ đúng</th>
        </tr></thead><tbody>{value.map((row,index)=><tr key={index}>
          <td>{enumText(row.type) || row.part_id}</td><td>{row.total_questions ?? row.total ?? 0}</td>
          <td>{row.correct_count ?? row.correct ?? 0}</td><td>{(row.total_questions ?? row.total)===0?'—':(row.accuracy ?? 0)+'%'}</td>
        </tr>)}</tbody></table></div>;
      }
      return <ol className="detail-list">{value.map((item,index)=><li key={index}><Value name={name} value={item}/></li>)}</ol>;
    }
    return <Fields data={value}/>;
  }
  if(name.endsWith('_at')) {
    const date=new Date(value);
    if(!Number.isNaN(date.getTime()))return <time dateTime={value}>{dateFormat.format(date)} (UTC+7)</time>;
  }
  if(['url','guid','image_url','cover_image_url'].includes(name)) {
    const url=webUrl(value);
    if(url)return <a href={url} target="_blank" rel="noopener noreferrer">{name==='image_url'?'Mở ảnh':value}</a>;
  }
  return <span className="detail-text">{enumText(value) || 'Chưa có'}</span>;
}
function Fields({data}) {
  return <dl className="detail-fields">{Object.entries(data).filter(([key])=>!hidden.has(key)).map(([key,value])=><div key={key}>
    <dt>{label(key)}</dt><dd><Value name={key} value={value}/></dd>
  </div>)}</dl>;
}
function quizAnswerText(snapshot,answer) {
  if(answer===null || answer===undefined)return 'Chưa trả lời';
  if(snapshot.type==='FILL_BLANK')return typeof answer==='string'?answer:'Chưa trả lời';
  const payload=snapshot.payload || {};
  if(snapshot.type==='ORDER') {
    return (answer.order || []).map(id=>(payload.tokens || []).find(item=>item.id===id)?.text || id).join(' ');
  }
  return (answer.pairs || []).map(pair=>{
    const left=(payload.left || []).find(item=>item.id===pair.left_id)?.text || pair.left_id;
    const right=(payload.right || []).find(item=>item.id===pair.right_id)?.text || pair.right_id;
    return left+' → '+right;
  }).join(String.fromCharCode(10));
}
function QuizAnswer({record}) {
  const snapshot=record.snapshot;
  const payload=snapshot.payload || {};
  const solution=snapshot.solution || {};
  const correct=snapshot.type==='FILL_BLANK'?(solution.answers || []).join(' / '):quizAnswerText(snapshot,solution);
  const metadata=Object.fromEntries(Object.entries(record).filter(([key])=>!['snapshot','answer'].includes(key)));
  return <>
    <Fields data={metadata}/>
    <section className="detail-section"><h3>{enumText(snapshot.type)}</h3>
      <Fields data={{prompt:snapshot.prompt}}/>
      {snapshot.type==='FILL_BLANK'&&<Fields data={{question_text:payload.text}}/>}
      <Fields data={{answer:quizAnswerText(snapshot,record.answer),solution:correct,explanation:snapshot.explanation}}/>
    </section>
  </>;
}
function ReadingAnswer({record}) {
  const snapshot=record.snapshot;
  const options=snapshot.options || [];
  const correct=options.filter(option=>option.is_correct).map(option=>option.label+'. '+option.option_text).join(' / ');
  const selected=options.find(option=>option.label===record.selected_label);
  const metadata=Object.fromEntries(Object.entries(record).filter(([key])=>!['snapshot','selected_label'].includes(key)));
  return <>
    <Fields data={metadata}/>
    <section className="detail-section"><h3>Câu hỏi lúc làm bài</h3>
      <Fields data={{part_id:snapshot.part_id,question_text:snapshot.question_text}}/>
      {snapshot.passages?.length>0&&<Fields data={{passages:snapshot.passages}}/>}
      <ul className="detail-list">{options.map(option=><li key={option.label}>
        {option.label}. {option.option_text}{option.is_correct?' — Đáp án đúng':''}
      </li>)}</ul>
      <Fields data={{selected_label:selected?selected.label+'. '+selected.option_text:record.selected_label,
        solution:correct,explanation:snapshot.explanation}}/>
    </section>
  </>;
}
export function RecordDetails({resource,record}) {
  return <div className="record-details">
    {resource==='quiz_answers'&&record.snapshot?.type
      ?<QuizAnswer record={record}/>
      :['practice_answers','mock_test_answers'].includes(resource)&&record.snapshot
        ?<ReadingAnswer record={record}/>:<Fields data={record}/>}
  </div>;
}
