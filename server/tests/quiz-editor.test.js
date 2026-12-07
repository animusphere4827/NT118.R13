import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import React from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {transformWithEsbuild} from 'vite';
import {validateQuizQuestion,gradeQuizAnswer} from '../backend/quiz-model.js';

const source=await readFile(new URL('../frontend/QuizFields.jsx',import.meta.url),'utf8');
const {code}=await transformWithEsbuild(source,'QuizFields.jsx',{jsx:'transform'});
const executable=code.replace(/^import .*;$/gm,'').replace('export function QuizFields','function QuizFields');
const QuizFields=new Function('React',executable+';return QuizFields;')(React);

function form(type,payload,solution) {
  let current={type,payload,solution};
  const tree=()=>QuizFields({...current,onChange:(payload,solution)=>{current={type,payload,solution};}});
  const nodes=()=>{
    const result=[];
    function walk(node) {
      if(Array.isArray(node)){node.forEach(walk);return;}
      if(!node||typeof node!=='object')return;
      result.push(node);
      walk(node.props?.children);
    }
    walk(tree());
    return result;
  };
  return {
    tree,
    current:()=>current,
    nodes,
    click:text=>{
      const button=nodes().find(node=>node.type==='button'&&[node.props.children].flat().join('')===text);
      assert.ok(button,'Missing button '+text);
      assert.ok(!button.props.disabled,'Disabled button '+text);
      button.props.onClick();
    },
    validate:()=>validateQuizQuestion({...current,prompt:'Question',explanation:'Explanation'})
  };
}

test('fill editor accepts text and several answers without JSON input',()=>{
  const editor=form('FILL_BLANK',{text:'Please reply _____ Friday.'},{answers:['by']});
  editor.click('Thêm đáp án');
  const inputs=editor.nodes().filter(node=>node.type==='input');
  inputs[1].props.onChange({target:{value:'before'}});
  assert.deepEqual(editor.validate().solution.answers,['by','before']);
  assert.equal(gradeQuizAnswer(editor.validate(),' BEFORE ').is_correct,true);
  editor.click('Bỏ đáp án 1');
  assert.deepEqual(editor.validate().solution.answers,['before']);
  const markup=renderToStaticMarkup(editor.tree());
  assert.ok(markup.includes('Câu có chỗ trống'));
  assert.ok(!markup.includes('json-input'));
});

test('matching editor preserves existing crossed IDs and updates the correct right item',()=>{
  const editor=form('MATCH',{
    left:[{id:'old_left_a',text:'invoice'},{id:'old_left_b',text:'deadline'}],
    right:[{id:'old_right_a',text:'due date'},{id:'old_right_b',text:'bill'}]
  },{pairs:[{left_id:'old_left_a',right_id:'old_right_b'},{left_id:'old_left_b',right_id:'old_right_a'}]});
  const inputs=editor.nodes().filter(node=>node.type==='input');
  assert.equal(inputs[1].props.value,'bill');
  inputs[1].props.onChange({target:{value:'invoice document'}});
  assert.equal(editor.current().payload.right[1].text,'invoice document');
  assert.equal(editor.current().payload.right[0].text,'due date');
  editor.click('Thêm cặp');
  const added=editor.nodes().filter(node=>node.type==='input').slice(-2);
  added[0].props.onChange({target:{value:'meeting'}});
  editor.nodes().filter(node=>node.type==='input').at(-1).props.onChange({target:{value:'session'}});
  assert.equal(editor.validate().solution.pairs.length,3);
  editor.click('Bỏ cặp 1');
  const saved=editor.validate();
  assert.equal(saved.payload.left.length,2);
  assert.ok(!saved.payload.right.some(item=>item.id==='old_right_b'));
  assert.equal(gradeQuizAnswer(saved,saved.solution).is_correct,true);
});

test('order editor displays canonical order and preserves IDs through editing and movement',()=>{
  const editor=form('ORDER',{tokens:[
    {id:'c_j',text:'the invoice?'},{id:'c_k',text:'Could you'},
    {id:'c_l',text:'a copy of'},{id:'c_m',text:'send me'}
  ]},{order:['c_k','c_m','c_l','c_j']});
  assert.deepEqual(editor.nodes().filter(node=>node.type==='input').map(node=>node.props.value),
    ['Could you','send me','a copy of','the invoice?']);
  editor.nodes().filter(node=>node.type==='input')[0].props.onChange({target:{value:'Would you'}});
  assert.equal(editor.current().payload.tokens.find(item=>item.id==='c_k').text,'Would you');
  const down=editor.nodes().find(node=>node.props?.['aria-label']==='Đưa mảnh 1 xuống');
  down.props.onClick();
  assert.deepEqual(editor.current().solution.order,['c_m','c_k','c_l','c_j']);
  const up=editor.nodes().find(node=>node.props?.['aria-label']==='Đưa mảnh 2 lên');
  up.props.onClick();
  assert.equal(gradeQuizAnswer(editor.validate(),{order:['c_k','c_m','c_l','c_j']}).is_correct,true);
});

test('order add and remove keep payload and solution consistent and honor minimum size',()=>{
  const editor=form('ORDER',{tokens:[{id:'a',text:'Hello'},{id:'b',text:'world'}]},{order:['a','b']});
  assert.equal(editor.nodes().find(node=>[node.props?.children].flat().join('')==='Bỏ mảnh 1').props.disabled,true);
  editor.click('Thêm mảnh câu');
  editor.nodes().filter(node=>node.type==='input').at(-1).props.onChange({target:{value:'today'}});
  assert.equal(editor.validate().solution.order.length,3);
  editor.click('Bỏ mảnh 2');
  assert.equal(editor.validate().solution.order.length,2);
  assert.ok(!editor.current().payload.tokens.some(item=>item.id==='b'));
});
