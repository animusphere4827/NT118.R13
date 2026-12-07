import {test} from 'node:test';
import assert from 'node:assert/strict';
import {cellValue,historyColumns} from '../frontend/table-values.js';

test('practice and mock histories use explicit columns without raw result objects',()=>{
  for(const resource of ['practice_attempts','mock_test_attempts']) {
    assert.ok(historyColumns[resource].includes('content_title'));
    assert.ok(historyColumns[resource].includes('total_questions'));
    assert.ok(!historyColumns[resource].includes('result'));
  }
  assert.ok(historyColumns.practice_answers.includes('selected_label'));
  assert.ok(historyColumns.mock_test_answers.includes('is_correct'));
});
test('results summarize scores and populated Parts or question types',()=>{
  assert.equal(cellValue('result',{correct_count:14,total_questions:15,accuracy:93.33,by_part:[
    {part_id:5,correct_count:14,total_questions:15},{part_id:6,correct_count:0,total_questions:0}
  ]}),'14/15 câu đúng · 93.33% · Part 5: 14/15');
  assert.equal(cellValue('result',{accuracy:0,by_type:[{type:'MATCH',correct_count:0,total_questions:3}]}),'0% · Nối cặp: 0/3');
  assert.equal(cellValue('result',null),'—');
  assert.equal(cellValue('result',{}),'Chưa có kết quả');
});
test('table cells preserve zero and ungraded answers and render Vietnam dates',()=>{
  assert.equal(cellValue('accuracy',0),'0%');
  assert.equal(cellValue('is_correct',false),'Sai');
  assert.equal(cellValue('is_correct',null),'Chưa chấm');
  const date=cellValue('submitted_at','2026-12-06T18:01:14.500Z');
  for(const text of ['07/12/2026','01:01','UTC+7'])assert.ok(date.includes(text));
  assert.equal(cellValue('submitted_at',null),'—');
  assert.equal(cellValue('submitted_at','invalid'),'invalid');
  assert.ok(!cellValue('data',{nested:{id:1}}).includes('{'));
  assert.equal(cellValue('answer',[]),'Chưa có');
});
