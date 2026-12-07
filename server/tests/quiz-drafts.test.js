import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createQuizDraft,changeQuizType} from '../frontend/quiz-drafts.js';

test('changing quiz type and returning preserves all original content and IDs',()=>{
  const original={
    quiz_set_id:3,position:1,type:'ORDER',
    prompt:'Sắp xếp câu yêu cầu gửi báo cáo.',
    explanation:'Please submit the report by Friday.',
    payload:JSON.stringify({tokens:[{id:'old_a',text:'Please'},{id:'old_b',text:'submit the report by Friday.'}]}),
    solution:JSON.stringify({order:['old_a','old_b']})
  };
  const drafts={};
  const fill=changeQuizType(original,'FILL_BLANK',drafts);
  assert.equal(fill.prompt,'');
  assert.equal(fill.explanation,'');
  assert.deepEqual(JSON.parse(fill.payload),{text:''});
  const edited={...fill,prompt:'Điền từ',payload:JSON.stringify({text:'Reply _____ Friday.'}),solution:JSON.stringify({answers:['by']}),explanation:'By Friday.'};
  const restored=changeQuizType(edited,'ORDER',drafts);
  assert.deepEqual(restored,original);
  assert.deepEqual(changeQuizType(restored,'FILL_BLANK',drafts),edited);
});

test('cycling through three quiz types preserves each draft and keeps untouched types blank',()=>{
  const drafts={};
  const fill={type:'FILL_BLANK',...createQuizDraft('FILL_BLANK'),prompt:'Original fill'};
  const match=changeQuizType(fill,'MATCH',drafts);
  const order=changeQuizType({...match,prompt:'Matching draft'},'ORDER',drafts);
  assert.equal(JSON.parse(order.payload).tokens.length,2);
  assert.ok(JSON.parse(order.payload).tokens.every(token=>token.text===''));
  assert.equal(changeQuizType(order,'MATCH',drafts).prompt,'Matching draft');
  assert.equal(changeQuizType(order,'FILL_BLANK',drafts).prompt,'Original fill');
});

test('same type is a no-op and new editor drafts do not inherit another question',()=>{
  const value={type:'ORDER',...createQuizDraft('ORDER')};
  const drafts={};
  assert.equal(changeQuizType(value,'ORDER',drafts),value);
  assert.deepEqual(drafts,{});
  changeQuizType({...value,prompt:'Question one'},'MATCH',drafts);
  const next=changeQuizType({type:'MATCH',...createQuizDraft('MATCH')},'ORDER',{});
  assert.equal(next.prompt,'');
});
