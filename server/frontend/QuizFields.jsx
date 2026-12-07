import React from 'react';

export function QuizFields({type,payload,solution,onChange}) {
  function changePayload(next) {
    onChange(next,solution);
  }

  function changeSolution(next) {
    onChange(payload,next);
  }

  function itemId(prefix) {
    return prefix+crypto.randomUUID().replaceAll('-','').slice(0,24);
  }

  if (type === 'FILL_BLANK') {
    return <section className="wide">
      <label>Câu có chỗ trống *
        <textarea required maxLength={1000} rows={3} value={payload.text}
          onChange={event=>changePayload({...payload,text:event.target.value})}/>
      </label>
      <p className="field-hint">Dùng _____ cho đúng một chỗ trống.</p>
      <fieldset className="options"><legend>Đáp án được chấp nhận</legend>
        {solution.answers.map((answer,index)=><div className="option-row" key={index}>
          <input required maxLength={500} aria-label={'Đáp án '+(index+1)} value={answer}
            onChange={event=>changeSolution({...solution,answers:solution.answers.map((value,i)=>i===index?event.target.value:value)})}/>
          <button type="button" disabled={solution.answers.length<=1}
            onClick={()=>changeSolution({...solution,answers:solution.answers.filter((_,i)=>i!==index)})}>Bỏ đáp án {index+1}</button>
        </div>)}
        <button type="button" disabled={solution.answers.length>=10}
          onClick={()=>changeSolution({...solution,answers:[...solution.answers,'']})}>Thêm đáp án</button>
      </fieldset>
    </section>;
  }

  if (type === 'MATCH') {
    function updateItem(side,id,text) {
      changePayload({...payload,[side]:payload[side].map(item=>item.id===id?{...item,text}:item)});
    }

    function addPair() {
      const left={id:itemId('l_'),text:''};
      const right={id:itemId('r_'),text:''};
      onChange({left:[...payload.left,left],right:[...payload.right,right]},
        {pairs:[...solution.pairs,{left_id:left.id,right_id:right.id}]});
    }

    function removePair(pair) {
      onChange({left:payload.left.filter(item=>item.id!==pair.left_id),
        right:payload.right.filter(item=>item.id!==pair.right_id)},
      {pairs:solution.pairs.filter(item=>item.left_id!==pair.left_id)});
    }

    return <section className="wide">
      <p className="field-hint">Hai nội dung trên cùng một hàng là một cặp đúng. Khi học, các mục được xáo trộn.</p>
      {solution.pairs.map((pair,index)=><section className="content-card" key={pair.left_id}>
        <div className="form-grid">
          <label>Vế trái {index+1} *
            <input required maxLength={1000} value={payload.left.find(item=>item.id===pair.left_id).text}
              onChange={event=>updateItem('left',pair.left_id,event.target.value)}/>
          </label>
          <label>Vế phải {index+1} *
            <input required maxLength={1000} value={payload.right.find(item=>item.id===pair.right_id).text}
              onChange={event=>updateItem('right',pair.right_id,event.target.value)}/>
          </label>
        </div>
        <button type="button" disabled={solution.pairs.length<=2} onClick={()=>removePair(pair)}>Bỏ cặp {index+1}</button>
      </section>)}
      <button type="button" disabled={solution.pairs.length>=20} onClick={addPair}>Thêm cặp</button>
    </section>;
  }

  function move(index,offset) {
    const order=[...solution.order];
    [order[index],order[index+offset]]=[order[index+offset],order[index]];
    changeSolution({...solution,order});
  }

  function addToken() {
    const token={id:itemId('t_'),text:''};
    onChange({tokens:[...payload.tokens,token]},{order:[...solution.order,token.id]});
  }

  function removeToken(id) {
    onChange({tokens:payload.tokens.filter(item=>item.id!==id)},
      {order:solution.order.filter(value=>value!==id)});
  }

  return <section className="wide">
    <p className="field-hint">Nhập các mảnh theo thứ tự câu đúng. Dùng nút lên/xuống để đổi thứ tự. Khi học, các mảnh được xáo trộn.</p>
    {solution.order.map((id,index)=><section className="content-card" key={id}>
      <label>Mảnh câu {index+1} *
        <input required maxLength={1000} value={payload.tokens.find(item=>item.id===id).text}
          onChange={event=>changePayload({tokens:payload.tokens.map(item=>item.id===id?{...item,text:event.target.value}:item)})}/>
      </label>
      <div className="inline-actions">
        <button type="button" aria-label={'Đưa mảnh '+(index+1)+' lên'} disabled={index===0} onClick={()=>move(index,-1)}>↑</button>
        <button type="button" aria-label={'Đưa mảnh '+(index+1)+' xuống'} disabled={index===solution.order.length-1} onClick={()=>move(index,1)}>↓</button>
        <button type="button" disabled={solution.order.length<=2} onClick={()=>removeToken(id)}>Bỏ mảnh {index+1}</button>
      </div>
    </section>)}
    <button type="button" disabled={solution.order.length>=20} onClick={addToken}>Thêm mảnh câu</button>
    <p className="editor-note">Câu đúng: {solution.order.map(id=>payload.tokens.find(item=>item.id===id).text).join(' ')}</p>
  </section>;
}
