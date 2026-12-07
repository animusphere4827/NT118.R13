import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import React from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {transformWithEsbuild} from 'vite';

const source=await readFile(new URL('../frontend/RecordDetails.jsx',import.meta.url),'utf8');
const {code}=await transformWithEsbuild(source,'RecordDetails.jsx',{jsx:'transform'});
const executable=code.replace(/^import .*;$/gm,'').replace('export function RecordDetails','function RecordDetails');
const RecordDetails=new Function('React',executable+';return RecordDetails;')(React);
const render=(resource,record)=>renderToStaticMarkup(React.createElement(RecordDetails,{resource,record}));

test('attempt details translate status, preserve zero values, show Vietnam day and result table',()=>{
  const html=render('quiz_attempts',{id:12,status:'SUBMITTED',correct_count:0,accuracy:0,
    submitted_at:'2026-12-06T18:01:14.500Z',result:{expired:false,by_type:[
      {type:'FILL_BLANK',total_questions:3,correct_count:0,accuracy:0},
      {type:'MATCH',total_questions:0,correct_count:0,accuracy:0}
    ]},edit_version:'internal-version'});
  assert.ok(html.includes('Đã nộp'));
  assert.ok(html.includes('07/12/2026'));
  assert.ok(html.includes('01:01:14'));
  assert.ok(html.includes('UTC+7'));
  assert.ok(html.includes('Điền khuyết'));
  assert.ok(html.includes('0%'));
  assert.ok(html.includes('<table>'));
  assert.ok(!html.includes('internal-version'));
  assert.ok(!html.includes('<pre>'));
});

test('RSS details render readable text and safe links without executing content',()=>{
  const html=render('news_articles',{title:'<script>alert(1)</script>',summary:'Article summary',
    category:'WORLD',url:'https://example.com/news',image_url:'javascript:alert(1)'});
  assert.ok(html.includes('Thế giới'));
  assert.ok(html.includes('Article summary'));
  assert.ok(html.includes('href="https://example.com/news"'));
  assert.ok(!html.includes('href="javascript:'));
  assert.ok(!html.includes('<script>'));
});

test('fill answer shows learner answer, correct word and explanation',()=>{
  const html=render('quiz_answers',{id:39,answer:'invoice',is_correct:true,snapshot:{
    type:'FILL_BLANK',prompt:'Điền từ',payload:{text:'Please send the _____.'},
    solution:{answers:['invoice']},explanation:'Invoice là hóa đơn.'
  }});
  for(const text of ['Điền khuyết','Please send the','Học viên trả lời','Đáp án đúng','invoice','Invoice là hóa đơn.'])assert.ok(html.includes(text),text);
});

test('matching and order answer IDs are resolved using frozen question snapshot',()=>{
  const match=render('quiz_answers',{answer:{pairs:[{left_id:'old_left',right_id:'old_right'}]},snapshot:{
    type:'MATCH',payload:{left:[{id:'old_left',text:'invoice'}],right:[{id:'old_right',text:'hóa đơn'}]},
    solution:{pairs:[{left_id:'old_left',right_id:'old_right'}]}
  }});
  assert.ok(match.includes('invoice → hóa đơn'));
  assert.ok(!match.includes('old_left'));
  const order=render('quiz_answers',{answer:{order:['b','a']},snapshot:{
    type:'ORDER',payload:{tokens:[{id:'a',text:'Please'},{id:'b',text:'reply'}]},solution:{order:['a','b']}
  }});
  assert.ok(order.includes('reply Please'));
  assert.ok(order.includes('Please reply'));
});

test('practice and mock answers display question, choice text and correct answer',()=>{
  for(const resource of ['practice_answers','mock_test_answers']) {
    const html=render(resource,{selected_label:'B',is_correct:false,snapshot:{
      question_text:'Arrive on _____.',part_id:5,explanation:'On time means punctual.',
      options:[{label:'A',option_text:'time',is_correct:true},{label:'B',option_text:'clock',is_correct:false}]
    }});
    for(const text of ['Arrive on','B. clock','A. time','Đáp án đúng','Sai','On time means punctual.'])assert.ok(html.includes(text),text);
  }
});

test('generic personal details support null, nested arrays, unknown fields and prototype-like strings',()=>{
  const html=render('course_vocabulary_progress',{completed_at:null,passed_count:0,words:[{word:'constructor',meaning_vi:'hàm tạo'}],
    is_correct:null,password_hash:'secret-hash',other:'__proto__'});
  assert.ok(html.includes('constructor'));
  assert.ok(html.includes('__proto__'));
  assert.ok(html.includes('Chưa chấm'));
  assert.ok(!html.includes('secret-hash'));
});
