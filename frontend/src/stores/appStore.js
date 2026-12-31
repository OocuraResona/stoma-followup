import { defineStore } from 'pinia'

const STORAGE_KEY = 'stoma_followup_demo_v1'
const SESSION_KEY = 'stoma_session_v1'

export const EMERGENCY_KEYWORDS = ['大出血', '出血不止', '晕厥', '休克', '剧烈腹痛', '造口发黑', '造口坏死', '高热不退', '意识不清']

function addDays(dateStr, days) {
  const d = new Date(dateStr + 'T00:00:00')
  d.setDate(d.getDate() + days)
  return d.toISOString().slice(0, 10)
}

function nowStr() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

export function maskPhone(phone = '') {
  if (!phone || phone.length < 7) return phone
  return phone.slice(0, 3) + '****' + phone.slice(-4)
}

function createInitialData() {
  return {
    session: {
      loggedIn: false,
      userId: null,
      username: '',
      roleCode: '', // 'admin' | 'nurse' | 'patient'
      roleName: '',
      displayName: '',
      staffId: null,
      patientId: null,
      largeFont: false,
    },
    loginFailures: {},
    departments: [
      { id: 1, name: '肠外科（重医附一院）', phone: '023-89012288', status: 1 },
    ],
    roles: [
      { id: 1, code: 'admin', name: '科室负责人（兼管理员）', scope: '本科室全局', version: 1, status: 1, menus: ['P-01','P-24','P-25','P-26','P-27','P-28','P-29','P-30','P-31','P-32','P-33','P-34','P-35','P-36','P-37','P-38'] },
      { id: 2, code: 'nurse', name: '随访医护人员', scope: '本人主管患者 + 专项授权', version: 1, status: 1, menus: ['P-01','P-11','P-12','P-13','P-14','P-15','P-16','P-17','P-18','P-19','P-20','P-21','P-22','P-23'] },
      { id: 3, code: 'patient', name: '造口术后患者', scope: '仅本人记录', version: 1, status: 1, menus: ['P-01','P-02','P-03','P-04','P-05','P-06','P-07','P-08','P-09','P-10'] },
    ],
    users: [
      { id: 1, deptId: 1, roleId: 1, roleCode: 'admin', username: 'admin', password: '123456', displayName: '张敏（科室负责人）', status: 1, staffId: 1, patientId: null },
      { id: 2, deptId: 1, roleId: 2, roleCode: 'nurse', username: 'nurse_wang', password: '123456', displayName: '王琳（主管护师）', status: 1, staffId: 2, patientId: null },
      { id: 3, deptId: 1, roleId: 2, roleCode: 'nurse', username: 'nurse_chen', password: '123456', displayName: '陈静（造口治疗师）', status: 1, staffId: 3, patientId: null },
      { id: 4, deptId: 1, roleId: 3, roleCode: 'patient', username: 'patient_li', password: '123456', displayName: '李明', status: 1, staffId: null, patientId: 1 },
    ],
    staff: [
      { id: 1, userId: 1, deptId: 1, staffNo: 'CY1001', name: '张敏', title: '副主任护师 / 科室负责人', phone: '13883001001', status: 1 },
      { id: 2, userId: 2, deptId: 1, staffNo: 'CY1002', name: '王琳', title: '主管护师', phone: '13883001002', status: 1 },
      { id: 3, userId: 3, deptId: 1, staffNo: 'CY1003', name: '陈静', title: '国际造口治疗师(ET)', phone: '13883001003', status: 1 },
    ],
    patients: [
      { id: 1, deptId: 1, userId: 4, fileNo: 'P20260001', creatorStaffId: 2, hospitalNo: 'ZY20261108', name: '李明', gender: '男', birth: '1965-05-14', phone: '13983112233', familyContact: '李小红（女儿）', familyPhone: '13983112299', status: 1 },
      { id: 2, deptId: 1, userId: null, fileNo: 'P20260002', creatorStaffId: 2, hospitalNo: 'ZY20261215', name: '周芳', gender: '女', birth: '1971-09-20', phone: '13983116677', familyContact: '陈建国（配偶）', familyPhone: '13983116688', status: 1 },
      { id: 3, deptId: 1, userId: null, fileNo: 'P20260003', creatorStaffId: 3, hospitalNo: 'ZY20261218', name: '赵强', gender: '男', birth: '1959-03-08', phone: '13983118899', familyContact: '赵明宇（儿子）', familyPhone: '13983118800', status: 1 },
    ],
    bindCodes: [
      { id: 1, code: 'STOMA2026', patientId: 2, staffId: 2, expiresAt: '2027-01-15 23:59', status: 1, createdAt: '2026-12-29 09:00' },
      { id: 2, code: 'EXPIRED99', patientId: 2, staffId: 2, expiresAt: '2026-12-20 12:00', status: 2, createdAt: '2026-12-19 12:00' },
    ],
    bindings: [
      { id: 1, patientId: 1, staffId: 2, active: true, startAt: '2026-11-18 10:20', endAt: null },
      { id: 2, patientId: 3, staffId: 3, active: true, startAt: '2026-12-22 14:00', endAt: null },
    ],
    changes: [
      { id: 1, bindingId: 1, patientId: 1, fromStaffId: 2, targetStaffId: 3, kind: '改绑主管医护', reason: '王琳护师近期外出进修，需临时交接给陈静造口治疗师', state: '待审批', opinion: '', reviewerId: null, createdAt: '2026-12-28 16:10' },
    ],
    grants: [
      { id: 1, patientId: 1, staffId: 3, grantorId: 1, expiresAt: '2027-01-10 18:00', reason: '造口周围皮肤渗漏多学科会诊', status: 1, createdAt: '2026-12-28 11:00' },
    ],
    assessments: [
      { id: 1, patientId: 1, staffId: 2, version: 1, localCond: '造口血运红润、高度适中、周围皮肤完好', stoolCond: '软便、无明显异味', psychState: '轻度焦虑，家属支持良好', selfCare: '已独立完成 1 次造口袋更换（合格）', opinion: '具备出院居家随访条件，重点关注出院第 1 周底盘裁剪贴合度', revisionReason: '', assessedAt: '2026-11-18 14:30' },
    ],
    surgeries: [
      { id: 1, patientId: 1, staffId: 2, diagnosis: '直肠癌', stomaType: '结肠造口（永久）', surgeryDate: '2026-11-10', dischargeDate: '2026-11-19', note: '腹腔镜 Miles 术，术后恢复平稳' },
      { id: 2, patientId: 2, staffId: 2, diagnosis: '低位直肠癌', stomaType: '回肠造口（临时）', surgeryDate: '2026-12-21', dischargeDate: '2026-12-29', note: '保护性回肠造口，计划 3–6 月后评估还纳' },
    ],
    teachings: [
      { id: 1, patientId: 1, staffId: 2, teachDate: '2026-11-18', topic: '造口袋规范更换、底盘裁剪与居家饮食指导', mastery: '基本掌握（能独立复述并完成更换）', note: '已同步推送图文宣教材料' },
    ],
    plans: [
      { id: 1, surgeryId: 1, patientId: 1, staffId: 2, label: '出院当天 (D0)', offsetDays: 0, planDate: '2026-11-19', state: '已访', adjustReason: '' },
      { id: 2, surgeryId: 1, patientId: 1, staffId: 2, label: '出院第 1 周 (+7天)', offsetDays: 7, planDate: '2026-11-26', state: '已访', adjustReason: '' },
      { id: 3, surgeryId: 1, patientId: 1, staffId: 2, label: '出院第 1 个月 (+30天)', offsetDays: 30, planDate: '2026-12-19', state: '逾期', adjustReason: '' },
      { id: 4, surgeryId: 1, patientId: 1, staffId: 2, label: '出院第 3 个月 (+90天)', offsetDays: 90, planDate: '2027-02-17', state: '到期', adjustReason: '演示置为到期态便于体验执行' },
      { id: 5, surgeryId: 1, patientId: 1, staffId: 2, label: '出院第 6 个月 (+180天)', offsetDays: 180, planDate: '2027-05-18', state: '待访', adjustReason: '' },
    ],
    attempts: [
      { id: 1, planId: 1, staffId: 2, methodId: 1, reached: true, contactAt: '2026-11-19 10:00', nextRetryAt: '', note: '出院前面谈完成' },
      { id: 2, planId: 2, staffId: 2, methodId: 2, reached: true, contactAt: '2026-11-26 15:20', nextRetryAt: '', note: '电话接通，指导皮肤清洁' },
    ],
    results: [
      { id: 1, planId: 1, attemptId: 1, staffId: 2, isMakeup: false, makeupReason: '', process: '出院前面谈复核造口袋更换流程与皮肤护理要点', conclusion: '造口状态良好，掌握出院自护要求', scaleRecordIds: [1], submittedAt: '2026-11-19 10:30' },
      { id: 2, planId: 2, attemptId: 2, staffId: 2, isMakeup: false, makeupReason: '', process: '电话随访排便规律与底盘贴合情况，指导饮食饮水', conclusion: '底盘贴合改善，无渗漏皮炎，按计划继续第 1 个月随访', scaleRecordIds: [2], submittedAt: '2026-11-26 15:40' },
    ],
    scales: [
      {
        id: 1, code: '01', version: 1, name: '01 人工造口患者出院前评估量表', scorable: false, status: '已发布',
        desc: '定性评估表（不算分），重点核查造口局部、自护准备、知识掌握与心理支持。',
        items: [
          { qid: 'Q1', dim: '造口局部', text: '造口血运红润、无明显水肿或回缩', type: 'bool' },
          { qid: 'Q2', dim: '自护准备', text: '患者或主要照顾者已独立完成 1 次造口袋更换（硬性指标）', type: 'bool' },
          { qid: 'Q3', dim: '异常识别', text: '能说出大出血、造口发黑、剧烈腹痛等需急诊就医的警示症状', type: 'bool' },
        ]
      },
      {
        id: 2, code: '02', version: 1, name: '02 人工造口患者自我护理能力随访量表', scorable: true, status: '已发布',
        desc: 'Likert 0–4 分（完全不同意→完全同意），按“操作技能”与“皮肤并发症识别”分维度独立计分。',
        items: [
          { qid: 'A1', dim: '操作技能', text: '我能够独立准确测量造口大小并规范裁剪底盘', max: 4 },
          { qid: 'A2', dim: '操作技能', text: '我能够按规范步骤完成造口袋清洁与更换', max: 4 },
          { qid: 'B1', dim: '皮肤与并发症识别', text: '我能及时发现底盘渗漏或周围皮肤发红刺激', max: 4 },
          { qid: 'B2', dim: '皮肤与并发症识别', text: '我知晓出现刺激性皮炎时的规范护理与求助途径', max: 4 },
        ]
      },
      {
        id: 3, code: '03', version: 1, name: '03 人工造口患者心理社会随访量表', scorable: true, status: '已发布',
        desc: 'Likert 1–5 分，评估心理适应与社会支持，独立计分不与其他量表累加。',
        items: [
          { qid: 'P1', dim: '心理适应', text: '我已经能够逐步接受造口带来的身体形象变化', max: 5 },
          { qid: 'P2', dim: '心理适应', text: '即使有造口，我仍感到生活有意义', max: 5 },
          { qid: 'S1', dim: '社会支持', text: '家人或朋友在造口护理与情绪上给予我充分理解与帮助', max: 5 },
        ]
      },
      {
        id: 4, code: '04', version: 1, name: '04 人工造口患者健康教育效果随访量表', scorable: true, status: '已发布',
        desc: '评估健康教育掌握度与复诊依从性（0–4 分）。',
        items: [
          { qid: 'E1', dim: '知识掌握', text: '我了解造口术后饮食调理原则与易产气/堵塞食物', max: 4 },
          { qid: 'E2', dim: '复诊依从', text: '我清楚下一次随访及专科门诊复查的时间安排', max: 4 },
        ]
      },
      {
        id: 5, code: '05', version: 1, name: '05 人工造口患者原发病监测随访量表', scorable: false, status: '已发布',
        desc: '定性预警表（不算分），聚焦原发病复发/转移监测与预警症状转诊。',
        items: [
          { qid: 'M1', dim: '复查依从', text: '是否按肿瘤专科计划完成近期血检/影像复查', type: 'bool' },
          { qid: 'M2', dim: '预警症状', text: '近期是否存在不明原因消瘦、持续腹痛或异常出血（有则建议提前转诊）', type: 'bool' },
        ]
      },
    ],
    scaleRecords: [
      { id: 1, planId: 1, patientId: 1, scaleId: 4, scaleCode: '04', scaleName: '04 人工造口患者健康教育效果随访量表', version: 1, scorable: true, reason: '出院当天评估健康教育掌握程度', dimScores: { '知识掌握': 3, '复诊依从': 4 }, recordedAt: '2026-11-19 10:20' },
      { id: 2, planId: 2, patientId: 1, scaleId: 2, scaleCode: '02', scaleName: '02 人工造口患者自我护理能力随访量表', version: 1, scorable: true, reason: '术后第 1 周评估居家造口自护能力', dimScores: { '操作技能': 6, '皮肤与并发症识别': 7 }, recordedAt: '2026-11-26 15:30' },
    ],
    articles: [
      { id: 1, title: '肠造口底盘规范裁剪与防渗漏指南', topic: '造口护理', status: '已发布', body: '1. 每次更换前用温水轻柔清洁造口周围皮肤并完全擦干；\n2. 测量造口直径后，底盘剪口比造口边缘大 1–2mm 为宜，切忌过大暴露皮肤或过小摩擦造口黏膜；\n3. 粘贴后用手掌轻压 3–5 分钟，利用体温增强底盘粘性。', attachmentName: '造口底盘裁剪图解手册.pdf', updatedAt: '2026-12-10 09:00' },
      { id: 2, title: '造口术后居家饮食调理与防堵塞要点', topic: '饮食指导', status: '已发布', body: '1. 细嚼慢咽、少食多餐，每日保证充足饮水；\n2. 术后早期减少芹菜、韭菜、菇类、坚果等高纤维易堵塞食物；\n3. 出现腹胀或排便明显减少时及时联系主管医护。', attachmentName: '造口饮食红绿灯清单.pdf', updatedAt: '2026-12-12 14:20' },
      { id: 3, title: '造口周围刺激性皮炎居家识别与处理（草稿）', topic: '并发症预防', status: '草稿', body: '若造口周围皮肤出现发红、灼痛或破溃，应检查底盘剪口是否过大，可使用造口护肤粉与无痛皮肤保护膜，持续不缓解须线上咨询或门诊处理。', attachmentName: '', updatedAt: '2026-12-26 11:05' },
    ],
    pushes: [
      { id: 1, articleId: 1, patientId: 1, staffId: 2, pushedAt: '2026-11-19 10:35', readAt: '2026-11-20 08:40' },
      { id: 2, articleId: 2, patientId: 1, staffId: 2, pushedAt: '2026-12-27 09:15', readAt: '' },
    ],
    aiConfig: {
      provider: 'DeepSeek',
      model: 'deepseek-chat',
      temperature: 0.3,
      timeoutSeconds: 10,
      strategy: 'AUTO',
      emergencyKeywords: [...EMERGENCY_KEYWORDS],
      baseUrl: 'https://api.deepseek.com/chat/completions',
      apiKeyConfigured: false,
    },
    knowledge: [
      {
        id: 1, version: 'KB-v1.0', articleIds: [1, 2], status: '已发布', reviewer: '张敏（科室负责人）',
        medicalCheck: '医务科已复核应答边界与急症拦截规则', updatedAt: '2026-12-15 10:00',
        sources: [
          { id: 1, articleId: 1, title: '肠造口底盘规范裁剪与防渗漏指南', topic: '造口护理', snapshot: '底盘剪口比造口边缘大 1-2mm，温水清洁擦干后轻压 3-5 分钟；出现渗漏发红可使用造口护肤粉与防漏膏。' },
          { id: 2, articleId: 2, title: '造口术后居家饮食调理与防堵塞要点', topic: '饮食指导', snapshot: '细嚼慢咽、少食多餐、充足饮水，早期减少芹菜、菇类、坚果等高纤维易堵塞食物。' },
        ]
      },
    ],
    prompts: [
      { id: 1, version: 'P-v1.0', active: true, content: '你是重医附一院肠外科造口术后随访助手。仅可依据已审核知识库作答，严禁作出医疗诊断或开具处方；凡命中急症词（大出血、晕厥、剧烈腹痛、造口发黑等）立即输出预设急诊警示并引导人工服务。', updatedAt: '2026-12-15 10:30' },
    ],
    questions: [
      { id: 1, patientId: 1, question: '造口底盘剪口应该留多大合适？', answer: '依据已审核宣教资料《肠造口底盘规范裁剪与防渗漏指南》：底盘剪口建议比造口实际边缘大 1–2mm，避免过大导致排泄物浸渍皮肤，也避免过小摩擦造口黏膜。', sources: ['肠造口底盘规范裁剪与防渗漏指南 (KB-v1.0)'], emergency: false, createdAt: '2026-12-25 19:20' },
    ],
    tickets: [
      { id: 1, patientId: 1, staffId: 2, questionId: null, content: '最近两天造口右侧底盘边缘有点发红发痒，换了一次底盘还是微微发红，需要抹护肤粉吗？', state: '待受理', reply: '', acceptedAt: '', repliedAt: '', closedAt: '', transferLog: [], createdAt: '2026-12-28 08:30', timeoutAlert: true },
    ],
    notices: [
      { id: 1, userId: 1, type: '咨询 24h 未受理超时', receiver: '张敏（科室负责人）', content: '患者李明工单 #1 超过 24 小时未受理，请协调转派', status: '投递失败', failReason: '站内通道超时', retries: 1, createdAt: '2026-12-29 08:35' },
      { id: 2, userId: 2, type: '随访到期提醒', receiver: '王琳（主管护师）', content: '患者李明（P20260001）出院第 3 个月随访任务待执行', status: '投递失败', failReason: '临时网络抖动', retries: 0, createdAt: '2026-12-29 08:00' },
      { id: 3, userId: 4, type: '宣教推送提醒', receiver: '李明', content: '主管护师王琳向您推送了《造口术后居家饮食调理与防堵塞要点》', status: '已送达', failReason: '', retries: 0, createdAt: '2026-12-27 09:15' },
    ],
    activities: [
      { id: 1, deptId: 1, title: '重医附一院肠外科造口康复科普沙龙（第 12 期）', location: '重医附一院 5 号楼 3 层宣教室', startsAt: '2027-01-10 09:30', signupDeadline: '2027-01-08 18:00', capacity: 30, status: '报名中', actualAt: '', summary: '' },
      { id: 2, deptId: 1, title: '造口居家皮肤护理实操工作坊', location: '肠外科造口门诊示教室', startsAt: '2027-01-14 14:30', signupDeadline: '2027-01-12 18:00', capacity: 15, status: '报名中', actualAt: '', summary: '' },
    ],
    registrations: [
      { id: 1, activityId: 1, patientId: 1, status: 1, attended: false, createdAt: '2026-12-26 10:00' },
    ],
    surveys: [
      {
        id: 1, version: 'v1.0', title: '肠外科造口术后随访服务满意度问卷', status: '已发布',
        questions: [
          { qid: 'Q1', type: 'single', required: true, text: '您对主管医护随访沟通态度的总体满意度？', options: ['非常满意', '满意', '一般', '不满意'] },
          { qid: 'Q2', type: 'single', required: true, text: '出院宣教与推送资料对您居家护理的帮助程度？', options: ['帮助很大', '有帮助', '帮助一般', '无帮助'] },
          { qid: 'Q3', type: 'multi', required: true, text: '您最希望平台增加哪类科普内容？（多选）', options: ['造口皮肤护理视频', '饮食食谱', '运动与出行建议', '病友交流活动'] },
          { qid: 'Q4', type: 'text', required: false, text: '您对科室随访服务还有哪些改进建议？', options: [] },
        ]
      }
    ],
    invitations: [
      { id: 1, surveyId: 1, planId: 2, patientId: 1, staffId: 2, status: '待填写', sentAt: '2026-12-27 16:00' },
    ],
    responses: [],
    reports: [
      {
        id: 1, patientId: 1, surgeryId: 1, staffId: 2, cutoff: '2026-12-28', version: 1, dueCount: 3, doneCount: 2,
        trends: [
          { scale: '02 自我护理能力 (v1)', dim: '操作技能', points: [{ date: '2026-11-26', score: 6, max: 8 }] },
          { scale: '02 自我护理能力 (v1)', dim: '皮肤与并发症识别', points: [{ date: '2026-11-26', score: 7, max: 8 }] },
          { scale: '04 健康教育效果 (v1)', dim: '知识掌握', points: [{ date: '2026-11-19', score: 3, max: 4 }] },
        ],
        createdAt: '2026-12-28 15:00'
      }
    ],
    methods: [
      { id: 1, name: '出院前面谈', status: 1 },
      { id: 2, name: '电话随访', status: 1 },
      { id: 3, name: '平台网络随访', status: 1 },
    ],
    audits: [
      { id: 1, actor: '张敏（admin）', action: '签发限时专项授权', target: '患者 P20260001 -> 陈静', time: '2026-12-28 11:00' },
      { id: 2, actor: '王琳（nurse_wang）', action: '生成康复报告 v1', target: '患者 P20260001 / 截止日 2026-12-28', time: '2026-12-28 15:00' },
    ],
  }
}

export const useAppStore = defineStore('app', {
  state: () => {
    const fresh = createInitialData()
    let data = fresh
    try {
      const saved = localStorage.getItem(STORAGE_KEY)
      if (saved) {
        const parsed = JSON.parse(saved)
        // 绝不从跨窗口共享的 localStorage 里恢复 session，彻底杜绝多窗口串台
        delete parsed.session
        data = { ...fresh, ...parsed, session: { ...fresh.session } }
      }
    } catch (_) {}
    // 当前窗口/标签页的登录会话严格只存于自己的 sessionStorage
    try {
      const winSession = sessionStorage.getItem(SESSION_KEY)
      if (winSession) {
        data.session = { ...fresh.session, ...JSON.parse(winSession) }
      }
    } catch (_) {}
    return data
  },
  getters: {
    currentStaff(state) {
      return state.staff.find(s => s.id === state.session.staffId) || null
    },
    currentPatient(state) {
      return state.patients.find(p => p.id === state.session.patientId) || null
    },
    visiblePatients(state) {
      if (state.session.roleCode === 'admin') return state.patients
      if (state.session.roleCode === 'patient') return state.patients.filter(p => p.id === state.session.patientId)
      const sid = state.session.staffId
      const now = new Date()
      return state.patients.filter(p => {
        const activeBind = state.bindings.find(b => b.patientId === p.id && b.active)
        if (activeBind && activeBind.staffId === sid) return true
        // Unbound patient created by this nurse (during bind-code stage)
        if (!activeBind && p.creatorStaffId === sid) return true
        // Active temporary special grant (t_patient_grant)
        const hasGrant = state.grants.some(g => g.patientId === p.id && g.staffId === sid && g.status === 1 && new Date(g.expiresAt.replace(' ', 'T')) > now)
        return hasGrant
      })
    },
  },
  actions: {
    setWindowSession(newSession) {
      this.session = { ...this.session, ...newSession }
      try {
        sessionStorage.setItem(SESSION_KEY, JSON.stringify(this.session))
      } catch (_) {}
    },
    persist() {
      try {
        sessionStorage.setItem(SESSION_KEY, JSON.stringify(this.session))
      } catch (_) {}
      try {
        // 写入 localStorage 时显式剥离 session，防止覆盖其他 Chrome 窗口的登录态
        const { session: _ignored, ...sharedDemoData } = this.$state
        localStorage.setItem(STORAGE_KEY, JSON.stringify(sharedDemoData))
      } catch (_) {}
    },
    resetDemo() {
      const keepSession = { ...this.session }
      const fresh = createInitialData()
      delete fresh.session
      this.$patch({ ...fresh, session: keepSession })
      try { localStorage.removeItem(STORAGE_KEY) } catch (_) {}
    },
    logAudit(action, target) {
      const actor = this.session.loggedIn ? `${this.session.displayName}（${this.session.username}）` : '匿名扫码'
      this.audits.unshift({ id: Date.now(), actor, action, target, time: nowStr() })
      this.persist()
    },
    getStaffName(staffId) {
      return this.staff.find(s => s.id === staffId)?.name || '未分配'
    },
    getPatientById(patientId) {
      return this.patients.find(p => p.id === patientId) || null
    },
    getActiveBinding(patientId) {
      return this.bindings.find(b => b.patientId === patientId && b.active) || null
    },
    getAccessTag(patientId) {
      if (this.session.roleCode !== 'nurse') return ''
      const sid = this.session.staffId
      const b = this.getActiveBinding(patientId)
      if (b && b.staffId === sid) return '本人主管'
      if (!b) return '本人建档(待绑定)'
      return '限时专项授权'
    },
    // IF-01 Login (5 consecutive failures -> lock 15 min)
    login(username, password) {
      const failRec = this.loginFailures[username] || { count: 0, lockedUntil: 0 }
      if (failRec.lockedUntil && Date.now() < failRec.lockedUntil) {
        const mins = Math.ceil((failRec.lockedUntil - Date.now()) / 60000)
        return { ok: false, msg: `账号已锁定，请 ${mins} 分钟后重试（连续失败 5 次触发锁定）` }
      }
      const u = this.users.find(x => x.username === username)
      if (!u || u.password !== password) {
        const nextCount = failRec.count + 1
        const lockedUntil = nextCount >= 5 ? Date.now() + 15 * 60 * 1000 : 0
        this.loginFailures[username] = { count: nextCount >= 5 ? 0 : nextCount, lockedUntil }
        this.persist()
        return { ok: false, msg: lockedUntil ? '连续失败 5 次，账号已锁定 15 分钟' : `账号或密码错误（已失败 ${nextCount}/5 次）` }
      }
      if (u.status !== 1) return { ok: false, msg: '该账号已停用，请联系科室负责人' }
      const role = this.roles.find(r => r.id === u.roleId)
      if (!role || role.status !== 1) return { ok: false, msg: '所属角色已停用' }
      this.loginFailures[username] = { count: 0, lockedUntil: 0 }
      this.session = {
        loggedIn: true,
        userId: u.id,
        username: u.username,
        roleCode: u.roleCode,
        roleName: role.name,
        displayName: u.displayName,
        staffId: u.staffId,
        patientId: u.patientId,
        largeFont: this.session.largeFont || false,
      }
      this.logAudit('登录系统', `${u.username} (${role.name})`)
      return { ok: true, roleCode: u.roleCode }
    },
    logout() {
      if (this.session.loggedIn) this.logAudit('退出登录', this.session.username)
      this.session = {
        loggedIn: false, userId: null, username: '', roleCode: '', roleName: '',
        displayName: '', staffId: null, patientId: null, largeFont: this.session.largeFont || false
      }
      try { sessionStorage.removeItem(SESSION_KEY) } catch (_) {}
    },
    // IF-04 Preview bind code
    previewBindCode(codeStr) {
      const bc = this.bindCodes.find(b => b.code.toUpperCase() === codeStr.trim().toUpperCase())
      if (!bc) return { ok: false, msg: '未找到该绑定码，请核对或联系医护重领' }
      if (bc.status !== 1 || new Date(bc.expiresAt.replace(' ', 'T')) < new Date()) {
        return { ok: false, msg: '绑定码已失效或已过期，请联系医护人员重新获取' }
      }
      const p = this.getPatientById(bc.patientId)
      const sName = this.getStaffName(bc.staffId)
      return {
        ok: true,
        data: {
          code: bc.code,
          maskedName: p.name[0] + '*',
          maskedPhone: maskPhone(p.phone),
          fileNo: p.fileNo,
          staffName: sName,
          expiresAt: bc.expiresAt,
        }
      }
    },
    // IF-05 Single-transaction QR verify + auto create patient account + bind + login
    confirmScanBind({ code, name, phone, password, familyContact = '', familyPhone = '' }) {
      const bc = this.bindCodes.find(b => b.code.toUpperCase() === code.trim().toUpperCase())
      if (!bc || bc.status !== 1 || new Date(bc.expiresAt.replace(' ', 'T')) < new Date()) {
        return { ok: false, msg: '绑定码已失效，请联系医护人员重新获取' }
      }
      const p = this.getPatientById(bc.patientId)
      const phoneOk = p.phone === phone.trim()
        || (p.phoneMasked && p.phoneMasked === maskPhone(phone.trim()))
        || (p.phone && p.phone.includes('*') && p.phone === maskPhone(phone.trim()))
      if (p.name !== name.trim() || !phoneOk) {
        return { ok: false, msg: '姓名或手机号与建档信息不符，请核对后重试' }
      }
      if (!password || password.length < 6) return { ok: false, msg: '请设置至少 6 位登录密码' }
      const existingBind = this.getActiveBinding(p.id)
      if (existingBind && existingBind.staffId !== bc.staffId) {
        return { ok: false, msg: '您已绑定其他主管医护，请走改绑审批流程' }
      }
      if (familyContact.trim()) p.familyContact = familyContact.trim()
      if (familyPhone.trim()) p.familyPhone = familyPhone.trim()
      // Create or activate patient user account
      let u = this.users.find(x => x.patientId === p.id)
      if (!u) {
        const newUid = Math.max(0, ...this.users.map(x => x.id)) + 1
        u = { id: newUid, deptId: 1, roleId: 3, roleCode: 'patient', username: phone.trim(), password, displayName: p.name, status: 1, staffId: null, patientId: p.id }
        this.users.push(u)
        p.userId = newUid
      } else {
        u.password = password
      }
      if (!existingBind) {
        this.bindings.push({ id: Date.now(), patientId: p.id, staffId: bc.staffId, active: true, startAt: nowStr(), endAt: null })
      }
      bc.status = 0 // consumed
      this.session = {
        loggedIn: true, userId: u.id, username: u.username, roleCode: 'patient',
        roleName: '造口术后患者', displayName: p.name, staffId: null, patientId: p.id, largeFont: false
      }
      this.logAudit('首次扫码激活绑定', `患者 ${p.fileNo} 绑定主管 ${this.getStaffName(bc.staffId)}`)
      return { ok: true, username: u.username }
    },
    // IF-23 Create patient profile
    createPatient({ name, gender, birth, phone, hospitalNo, familyContact = '', familyPhone = '' }) {
      const id = Math.max(0, ...this.patients.map(p => p.id)) + 1
      const fileNo = `P2026${String(id).padStart(4, '0')}`
      const rec = { id, deptId: 1, userId: null, fileNo, creatorStaffId: this.session.staffId || 2, hospitalNo, name, gender, birth, phone, familyContact, familyPhone, status: 1 }
      this.patients.unshift(rec)
      this.logAudit('新建患者档案', `${fileNo} ${name}`)
      return rec
    },
    // IF-31 Issue 24h one-time bind code (invalidates previous unused codes)
    issueBindCode(patientId) {
      this.bindCodes.forEach(b => { if (b.patientId === patientId && b.status === 1) b.status = 2 })
      const rand = Math.random().toString(36).slice(2, 6).toUpperCase()
      const code = `ST${patientId}${rand}`
      const exp = new Date(Date.now() + 24 * 3600 * 1000)
      const p2 = (n) => String(n).padStart(2, '0')
      const expiresAt = `${exp.getFullYear()}-${p2(exp.getMonth() + 1)}-${p2(exp.getDate())} ${p2(exp.getHours())}:${p2(exp.getMinutes())}`
      const rec = { id: Date.now(), code, patientId, staffId: this.session.staffId || 2, expiresAt, status: 1, createdAt: nowStr() }
      this.bindCodes.unshift(rec)
      this.logAudit('签发 24h 绑定码', `患者#${patientId} -> ${code}`)
      return rec
    },
    // IF-32 Generate 5 follow-up plans (D0, +7, +30, +90, +180)
    generateFivePlans(surgeryId) {
      const surg = this.surgeries.find(s => s.id === surgeryId)
      if (!surg) return { ok: false, msg: '请先登记手术与出院日期' }
      const exists = this.plans.filter(p => p.surgeryId === surgeryId)
      if (exists.length > 0) return { ok: false, msg: '该手术已生成五次随访计划（幂等保护，不重复生成）' }
      const b = this.getActiveBinding(surg.patientId)
      const sid = b ? b.staffId : (this.session.staffId || 2)
      const offsets = [
        [0, '出院当天 (D0)'],
        [7, '出院第 1 周 (+7天)'],
        [30, '出院第 1 个月 (+30天)'],
        [90, '出院第 3 个月 (+90天)'],
        [180, '出院第 6 个月 (+180天)'],
      ]
      let nextId = Math.max(0, ...this.plans.map(x => x.id)) + 1
      offsets.forEach(([off, label]) => {
        this.plans.push({
          id: nextId++, surgeryId, patientId: surg.patientId, staffId: sid,
          label, offsetDays: off, planDate: addDays(surg.dischargeDate, off),
          state: off === 0 ? '到期' : '待访', adjustReason: ''
        })
      })
      this.logAudit('生成五次随访计划', `手术#${surgeryId} 基准出院日 ${surg.dischargeDate}`)
      return { ok: true, msg: '已按出院日 D0/+7/+30/+90/+180 生成 5 条随访计划' }
    },
    // IF-77 Update discharge date & reschedule ONLY unfinished plans
    rescheduleDischarge(surgeryId, newDischargeDate, reason) {
      const surg = this.surgeries.find(s => s.id === surgeryId)
      if (!surg) return { ok: false, msg: '未找到手术记录' }
      if (newDischargeDate < surg.surgeryDate) return { ok: false, msg: '出院日期不能早于手术日期' }
      surg.dischargeDate = newDischargeDate
      let count = 0
      this.plans.forEach(p => {
        if (p.surgeryId === surgeryId && p.state !== '已访') {
          p.planDate = addDays(newDischargeDate, p.offsetDays)
          p.adjustReason = reason
          count++
        }
      })
      this.logAudit('更正出院日并重排计划', `手术#${surgeryId} -> ${newDischargeDate}，重排 ${count} 条未完成任务`)
      return { ok: true, count }
    },
    // IF-11 AI Q&A with hard emergency interception
    askAi(questionText) {
      const pid = this.session.patientId || 1
      const hitWord = EMERGENCY_KEYWORDS.find(k => questionText.includes(k))
      let rec
      if (hitWord) {
        rec = {
          id: Date.now(), patientId: pid, question: questionText,
          answer: `【急症安全警示】您的问题命中急症关键词“${hitWord}”。请立即前往就近医院急诊就医或马上联系您的主管医护人员！系统已拦截模型作答，并为您开启人工咨询绿色通道。`,
          sources: ['医务科急症安全拦截规则（预设应答）'], emergency: true, createdAt: nowStr()
        }
      } else {
        const publishedKb = this.knowledge.find(k => k.status === '已发布')
        const matched = this.articles.filter(a => a.status === '已发布' && (
          questionText.includes('饮食') || questionText.includes('吃') ? a.topic === '饮食指导' : a.topic === '造口护理'
        ))
        const src = matched[0] || this.articles.find(a => a.status === '已发布')
        rec = {
          id: Date.now(), patientId: pid, question: questionText,
          answer: src
            ? `依据科室已审核资料《${src.title}》为您整理建议：\n${src.body}\n\n（注：本答复仅作术后居家护理参考，不替代面诊与医疗诊断；如症状持续或加重请申请人工咨询。）`
            : '当前知识库暂无匹配已审核资料，建议点击下方“申请人工服务”由主管医护为您解答。',
          sources: src ? [`${src.title} (${publishedKb?.version || 'KB-v1.0'})`] : [],
          emergency: false, createdAt: nowStr()
        }
      }
      this.questions.push(rec)
      this.persist()
      return rec
    },
    // IF-43 Generate versioned recovery report snapshot
    generateReport(patientId, surgeryId, cutoff) {
      const surgeryPlans = this.plans.filter(p => p.patientId === patientId && p.surgeryId === surgeryId)
      const due = surgeryPlans.filter(p => p.planDate <= cutoff)
      const done = due.filter(p => p.state === '已访')
      const prevVers = this.reports.filter(r => r.surgeryId === surgeryId && r.cutoff === cutoff)
      const nextVer = prevVers.length > 0 ? Math.max(...prevVers.map(r => r.version)) + 1 : 1
      const recs = this.scaleRecords.filter(sr => sr.patientId === patientId && sr.scorable)
      const trendMap = {}
      recs.forEach(sr => {
        Object.entries(sr.dimScores || {}).forEach(([dim, sc]) => {
          const key = `${sr.scaleName} (v${sr.version})__${dim}`
          if (!trendMap[key]) trendMap[key] = { scale: `${sr.scaleName} (v${sr.version})`, dim, points: [] }
          trendMap[key].points.push({ date: sr.recordedAt.slice(0, 10), score: sc, max: 10 })
        })
      })
      const rep = {
        id: Date.now(), patientId, surgeryId, staffId: this.session.staffId || 2,
        cutoff, version: nextVer, dueCount: due.length, doneCount: done.length,
        trends: Object.values(trendMap), createdAt: nowStr()
      }
      this.reports.unshift(rep)
      this.logAudit('生成康复报告', `患者#${patientId} 手术#${surgeryId} 截止日 ${cutoff} v${nextVer}`)
      return rep
    }
  }
})
