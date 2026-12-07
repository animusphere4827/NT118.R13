const emptyContent = {
  FILL_BLANK: {payload:{text:''},solution:{answers:['']}},
  MATCH: {
    payload:{left:[{id:'l1',text:''},{id:'l2',text:''}],right:[{id:'r1',text:''},{id:'r2',text:''}]},
    solution:{pairs:[{left_id:'l1',right_id:'r1'},{left_id:'l2',right_id:'r2'}]}
  },
  ORDER: {payload:{tokens:[{id:'t1',text:''},{id:'t2',text:''}]},solution:{order:['t1','t2']}}
};

export function createQuizDraft(type) {
  const content = emptyContent[type];
  return {
    prompt:'',
    explanation:'',
    payload:JSON.stringify(content.payload,null,2),
    solution:JSON.stringify(content.solution,null,2)
  };
}

export function changeQuizType(values,type,drafts) {
  if (type === values.type) return values;
  drafts[values.type] = {
    prompt:values.prompt,
    explanation:values.explanation,
    payload:values.payload,
    solution:values.solution
  };
  return {...values,type,...(drafts[type] || createQuizDraft(type))};
}
