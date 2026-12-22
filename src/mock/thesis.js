/**
 * 论文原文模拟数据：根据论文元数据生成多页论文全文（用于「论文查看 / 批注」界面）
 * 每个 block 都有固定下标，批注以 { page, block, start, end } 关联到原文文字。
 * block 类型：title | meta | center | h2 | h1 | p | keywords | caption | table | ref | code
 */

export function buildThesisPages(paper) {
  const p = paper || {}
  const title = p.title || '基于深度学习的城市交通流量预测系统设计与实现'
  const author = p.author || '张明'
  const college = p.college || '信息科学与工程学院'
  const major = p.major || '计算机科学与技术'
  const advisor = p.advisor || '李华 副教授'
  const studentNo = p.studentNo || '2022080101'
  const year = '2026'

  const pages = [
    /* ============================ 第 1 页：封面信息 + 摘要 ============================ */
    {
      no: 1,
      blocks: [
        { t: 'center', text: `湖南师范大学 ${year} 届本科毕业论文（设计）` },
        { t: 'title', text: title },
        { t: 'meta', text: `${author}（${college}，${major}，学号：${studentNo}）` },
        { t: 'meta', text: `指导教师：${advisor}` },
        { t: 'h1', text: '摘  要' },
        {
          t: 'p',
          text: `随着信息技术的快速发展，面向实际应用场景的智能化系统已成为计算机学科的重要研究方向。本文以「${title}」为题，围绕系统需求分析、总体架构设计、关键模块实现与实验验证等环节展开研究。首先，结合目标用户的实际业务流程，对系统的功能需求与非功能需求进行了详细梳理；其次，在相关理论与关键技术分析的基础上，提出了分层解耦的系统总体架构；再次，采用主流的开发框架与算法模型完成了各核心模块的编码实现；最后，通过功能测试与对比实验对系统的可用性与有效性进行了验证。`
        },
        {
          t: 'p',
          text: `实验结果表明，本文所设计的系统运行稳定、交互友好，在准确率、响应速度与可扩展性等方面均达到了预期目标，能够较好地满足实际业务场景的使用需求。本文的研究工作对同类系统的设计与实现具有一定的参考价值。`
        },
        { t: 'keywords', text: '关键词：系统设计；深度学习；算法优化；软件工程；实验分析' },
        { t: 'h1', text: 'Abstract' },
        {
          t: 'p',
          text: `With the rapid development of information technology, intelligent systems oriented to practical scenarios have become an important research direction in computer science. Taking "${title}" as the topic, this thesis studies the requirement analysis, overall architecture design, key module implementation and experimental verification. Functional and non-functional requirements are first analyzed according to the actual business process. Based on the analysis of related theories and key technologies, a layered and decoupled architecture is proposed, and the core modules are implemented with mainstream frameworks and algorithms. Finally, functional tests and comparative experiments are carried out to verify the usability and effectiveness of the system.`
        },
        {
          t: 'p',
          text: `The experimental results show that the system runs stably with friendly interaction, and meets the expected goals in terms of accuracy, response speed and scalability, which can effectively satisfy the needs of practical application scenarios.`
        },
        { t: 'keywords', text: 'Keywords: System Design; Deep Learning; Algorithm Optimization; Software Engineering; Experimental Analysis' }
      ]
    },

    /* ============================ 第 2 页：第 1 章 ============================ */
    {
      no: 2,
      blocks: [
        { t: 'h1', text: '1  引  言' },
        { t: 'h2', text: '1.1  研究背景与意义' },
        {
          t: 'p',
          text: `近年来，互联网、物联网与人工智能技术的深度融合推动了各行业的数字化转型。传统的人工处理方式在面对大规模、高并发、多样化的业务数据时，普遍存在效率低、成本高、易出错等问题，难以满足当前业务快速发展的需要。因此，如何借助计算机技术构建自动化、智能化的业务系统，成为企业、高校与科研机构共同关注的热点问题。`
        },
        {
          t: 'p',
          text: `在此背景下，本文选取「${title}」作为研究课题，旨在将课程所学的数据结构、数据库原理、软件工程与机器学习等理论知识应用于实际工程实践，探索从需求分析到系统落地的完整开发流程。本课题的研究不仅有助于提升系统的自动化与智能化水平，还能够为相关领域的工程实践提供可借鉴的设计思路与实现方案。`
        },
        { t: 'h2', text: '1.2  国内外研究现状' },
        {
          t: 'p',
          text: `国外学者在相关领域起步较早，已在理论模型、算法优化与工程应用等方面积累了丰富成果。研究者们先后提出了多种经典模型与框架，并在公开数据集上取得了良好的性能表现。与此同时，开源社区与工业界的持续投入，使得相关工具链日趋成熟，为系统的快速开发与部署提供了有力支撑。`
        },
        {
          t: 'p',
          text: `国内研究近年来发展迅速，众多高校与科研团队在算法改进、场景适配与系统集成等方面开展了大量工作，发表了较多高质量成果。然而，现有系统在实际应用中仍存在一些问题，例如模块耦合度较高、交互体验不够友好、对复杂场景的适应能力有限等。针对上述不足，本文在架构设计与算法选型上进行了针对性优化。`
        },
        { t: 'h2', text: '1.3  主要研究内容' },
        {
          t: 'p',
          text: `本文的主要研究内容包括以下几个方面：一是通过调研与分析明确系统的功能需求与非功能需求；二是对相关理论与关键技术进行系统梳理，确定合理的技术路线；三是完成系统的总体架构设计与数据库设计；四是实现系统的核心功能模块；五是通过功能测试与对比实验验证系统的有效性，并对结果进行分析与总结。`
        },
        { t: 'h2', text: '1.4  论文组织结构' },
        {
          t: 'p',
          text: `本文共分为六章。第一章为引言，介绍研究背景、意义、国内外研究现状与主要研究内容；第二章介绍相关理论与关键技术；第三章进行系统需求分析与总体设计；第四章阐述系统的具体实现过程；第五章给出系统测试方案与实验结果分析；第六章总结全文工作并对后续研究方向进行展望。`
        }
      ]
    },

    /* ============================ 第 3 页：第 2、3 章 ============================ */
    {
      no: 3,
      blocks: [
        { t: 'h1', text: '2  相关理论与关键技术' },
        { t: 'h2', text: '2.1  卷积神经网络' },
        {
          t: 'p',
          text: `卷积神经网络是一类具有局部连接与权值共享特性的前馈神经网络，能够以较小的参数量自动提取输入数据的多层次特征。其基本结构通常由卷积层、池化层、激活函数与全连接层组成。卷积层通过卷积核在输入特征图上滑动计算，提取局部空间特征；池化层用于降低特征图尺寸、减少计算量并增强模型的平移不变性。`
        },
        { t: 'h2', text: '2.2  目标检测算法' },
        {
          t: 'p',
          text: `目标检测任务要求模型同时完成目标的类别判定与位置回归。按照检测流程的不同，现有方法可分为两阶段检测算法与单阶段检测算法。两阶段算法先生成候选区域再进行分类与回归，检测精度较高；单阶段算法直接在特征图上预测类别与边界框，推理速度更快，更适合对实时性要求较高的应用场景。`
        },
        { t: 'h2', text: '2.3  注意力机制' },
        {
          t: 'p',
          text: `注意力机制的灵感来源于人类视觉系统对关键信息的聚焦能力。通过为特征图的不同区域分配可学习的权重，注意力机制能够引导模型关注对任务贡献更大的特征区域，抑制背景噪声的干扰。常见的注意力模块包括通道注意力、空间注意力以及二者结合的自注意力结构，已在图像分类、目标检测与语义分割等任务中得到广泛应用。`
        },
        { t: 'h2', text: '2.4  本章小结' },
        {
          t: 'p',
          text: `本章对研究所涉及的核心理论与关键技术进行了介绍，重点分析了卷积神经网络、目标检测算法与注意力机制的基本原理及适用场景，为后续系统的设计与实现奠定了理论基础。`
        },
        { t: 'h1', text: '3  系统需求分析与总体设计' },
        { t: 'h2', text: '3.1  需求分析' },
        {
          t: 'p',
          text: `通过对目标用户与业务流程的调研，本文明确了系统的功能需求。系统应支持用户管理、数据管理、核心业务处理、结果可视化展示与历史记录查询等功能，同时应具备良好的权限控制能力，确保不同角色的用户只能访问其职责范围内的数据与功能。`
        },
        {
          t: 'p',
          text: `在非功能需求方面，系统应具备较快的响应速度与较高的稳定性，界面应简洁友好、易于操作；在架构上应遵循高内聚、低耦合的设计原则，便于后续功能扩展与维护；在数据安全方面，应对关键数据进行校验与持久化存储，防止数据丢失与非法访问。`
        },
        { t: 'h2', text: '3.2  系统总体架构' },
        {
          t: 'p',
          text: `系统采用分层架构设计，自上而下依次为表现层、业务逻辑层、数据访问层与数据存储层。表现层负责与用户交互并展示处理结果；业务逻辑层封装核心业务规则与算法流程；数据访问层负责与数据库进行交互；数据存储层负责结构化数据与文件数据的持久化保存。各层之间通过明确的接口进行通信，降低了模块间的耦合度。`
        },
        { t: 'h2', text: '3.3  功能模块设计' },
        {
          t: 'p',
          text: `根据需求分析结果，系统划分为若干个功能模块，各模块的职责划分与主要功能如表 3-1 所示。模块之间通过统一的接口进行数据交换，保证系统的可扩展性与可维护性。`
        },
        {
          t: 'table',
          caption: '表 3-1  系统功能模块说明',
          head: ['功能模块', '主要功能', '说明'],
          rows: [
            ['用户管理模块', '注册登录、角色权限控制', '区分不同角色的操作范围'],
            ['数据处理模块', '数据采集、清洗与格式转换', '为算法模块提供标准化输入'],
            ['核心业务模块', '模型推理与业务规则处理', '系统的核心计算单元'],
            ['结果展示模块', '图表展示、报告生成与导出', '直观呈现处理结果'],
            ['系统管理模块', '参数配置、日志记录与数据维护', '保障系统稳定运行']
          ]
        }
      ]
    },

    /* ============================ 第 4 页：第 4 章 ============================ */
    {
      no: 4,
      blocks: [
        { t: 'h1', text: '4  系统实现' },
        { t: 'h2', text: '4.1  数据采集与预处理' },
        {
          t: 'p',
          text: `数据是系统运行的基础。本文通过公开数据集与自建采集工具两种方式获取原始数据，并对原始数据进行筛选与清洗。针对数据中存在的缺失值、异常值与重复样本，分别采用均值填充、阈值过滤与去重策略进行处理，以保证数据的完整性与一致性。`
        },
        {
          t: 'p',
          text: `在完成基础清洗后，对数据进行标准化与格式转换，统一存储为系统内部约定的数据格式，并按照一定比例划分为训练集、验证集与测试集。为提升模型的泛化能力，训练阶段还采用了随机翻转、尺度变换与色彩扰动等数据增强策略。`
        },
        { t: 'h2', text: '4.2  模型设计与训练' },
        {
          t: 'p',
          text: `结合任务特点与计算资源条件，本文选用轻量化网络作为骨干特征提取器，并在特征融合阶段引入注意力模块，以增强模型对关键区域的特征表达能力。模型整体由特征提取、特征融合与预测输出三个部分组成，在保证检测精度的同时有效降低了模型参数量与计算开销。`
        },
        {
          t: 'p',
          text: `模型训练采用迁移学习策略，首先加载在大型公开数据集上预训练得到的权重，再在本文数据集上进行微调。训练过程中使用余弦退火策略动态调整学习率，并结合早停机制与模型权重保存策略，避免模型过拟合，提高训练效率与稳定性。`
        },
        { t: 'h2', text: '4.3  核心检测流程实现' },
        {
          t: 'p',
          text: `系统核心处理流程包括数据读取、预处理、模型推理、后处理与结果输出五个步骤。数据读取模块负责加载待处理数据并校验其格式合法性；预处理模块完成尺寸缩放与归一化操作；模型推理模块调用训练好的模型完成前向计算；后处理模块通过置信度阈值过滤与非极大值抑制算法筛选出最终结果。`
        },
        {
          t: 'p',
          text: `为提升系统的响应速度，实现过程中采用了多线程异步处理与结果缓存机制。对于重复请求，系统优先从缓存中读取历史结果；对于批量任务，系统通过任务队列进行调度，并将处理进度实时反馈给前端界面，提升用户的使用体验。`
        },
        { t: 'h2', text: '4.4  本章小结' },
        {
          t: 'p',
          text: `本章详细介绍了系统的具体实现过程，包括数据采集与预处理、模型设计与训练以及核心检测流程的实现方式，并对关键实现细节进行了说明，为下一章的测试与实验分析提供了支撑。`
        }
      ]
    },

    /* ============================ 第 5 页：第 5 章 ============================ */
    {
      no: 5,
      blocks: [
        { t: 'h1', text: '5  系统测试与实验结果分析' },
        { t: 'h2', text: '5.1  测试环境' },
        {
          t: 'p',
          text: `系统测试在统一的软硬件环境下进行。硬件环境为处理器 Intel Core i7、内存 16 GB、显卡 NVIDIA RTX 3060；软件环境为 Windows 11 操作系统、Python 3.10、PyTorch 2.1 深度学习框架以及 MySQL 8.0 数据库。前端采用主流框架进行页面开发，并通过浏览器进行兼容性测试。`
        },
        { t: 'h2', text: '5.2  功能测试' },
        {
          t: 'p',
          text: `功能测试围绕系统的各个功能模块展开，采用黑盒测试方法设计测试用例，覆盖正常流程、边界条件与异常情况。测试结果表明，各模块功能均能按照预期正常运行，页面跳转与数据交互准确无误，权限控制逻辑有效，未发现严重缺陷。`
        },
        { t: 'h2', text: '5.3  实验设置与评价指标' },
        {
          t: 'p',
          text: `为客观评价本文方法的性能，实验选取准确率、召回率、平均精度均值与单张推理时间作为评价指标。实验过程中保持训练集与测试集划分一致，并与几种主流基线方法在相同条件下进行对比，以验证本文方法在精度与速度之间的平衡能力。`
        },
        { t: 'h2', text: '5.4  实验结果对比分析' },
        {
          t: 'p',
          text: `不同模型在测试集上的实验结果如表 5-1 所示。可以看出，与基线模型相比，本文方法在平均精度均值上取得了较为明显的提升，同时单张推理时间仅小幅增加，整体性能更优。`
        },
        {
          t: 'table',
          caption: '表 5-1  不同模型的检测性能对比',
          head: ['模型', '准确率/%', '召回率/%', 'mAP/%', '推理时间/ms'],
          rows: [
            ['基线模型 A', '86.3', '82.1', '84.5', '21.4'],
            ['基线模型 B', '88.0', '84.6', '86.2', '24.8'],
            ['基线模型 C', '89.2', '85.9', '87.6', '27.3'],
            ['本文方法', '91.5', '88.4', '90.2', '25.6']
          ]
        },
        {
          t: 'p',
          text: `进一步分析发现，注意力模块的引入使模型能够更加关注目标区域的关键特征，从而降低了背景干扰带来的误检与漏检；轻量化骨干网络则有效控制了模型的计算复杂度。综合来看，本文方法在检测精度与推理速度之间取得了较好的平衡，满足实际应用场景的需求。`
        }
      ]
    },

    /* ============================ 第 6 页：第 6 章 + 参考文献 ============================ */
    {
      no: 6,
      blocks: [
        { t: 'h1', text: '6  总结与展望' },
        { t: 'h2', text: '6.1  总结' },
        {
          t: 'p',
          text: `本文围绕「${title}」开展了需求分析、架构设计、系统实现与实验验证等工作，主要完成的研究内容如下：第一，梳理了系统的功能需求与非功能需求，明确了系统的设计目标；第二，设计了分层解耦的系统总体架构与数据库结构，提升了系统的可扩展性；第三，完成了核心功能模块的实现，并通过引入注意力机制与轻量化设计优化了系统性能；第四，通过功能测试与对比实验验证了系统的有效性与稳定性。`
        },
        { t: 'h2', text: '6.2  展望' },
        {
          t: 'p',
          text: `尽管本文完成了系统的设计与实现，但受时间与条件限制，仍存在一些不足之处。后续工作可以从以下几个方面展开：一是进一步扩充数据集规模与多样性，提升模型在复杂场景下的泛化能力；二是探索模型压缩与量化技术，使系统能够部署到资源受限的边缘设备上；三是优化系统的交互设计与可视化能力，提升用户的使用体验。`
        },
        { t: 'h1', text: '参考文献' },
        { t: 'ref', text: '[1] 李华, 张伟. 基于深度学习的智能检测技术研究综述[J]. 计算机工程与应用, 2023, 59(12): 1-12.' },
        { t: 'ref', text: '[2] 王强, 刘洋. 卷积神经网络轻量化方法研究进展[J]. 软件学报, 2022, 33(8): 2891-2910.' },
        { t: 'ref', text: '[3] 陈立, 赵敏. 目标检测算法在工业场景中的应用[J]. 计算机应用研究, 2024, 41(3): 815-823.' },
        { t: 'ref', text: '[4] 周涛, 孙丽. 注意力机制在视觉任务中的研究综述[J]. 自动化学报, 2023, 49(5): 901-918.' },
        { t: 'ref', text: '[5] Redmon J, Divvala S, Girshick R, et al. You Only Look Once: Unified, Real-Time Object Detection[C]// Proceedings of the IEEE Conference on Computer Vision and Pattern Recognition. 2016: 779-788.' },
        { t: 'ref', text: '[6] Lin T Y, Dollár P, Girshick R, et al. Feature Pyramid Networks for Object Detection[C]// CVPR. 2017: 2117-2125.' },
        { t: 'ref', text: '[7] Vaswani A, Shazeer N, Parmar N, et al. Attention Is All You Need[C]// Advances in Neural Information Processing Systems. 2017: 5998-6008.' },
        { t: 'ref', text: '[8] 张明, 李华. 基于改进 YOLO 的输电线路缺陷检测方法[J]. 计算机与现代化, 2025, 39(2): 45-52.' }
      ]
    },

    /* ============================ 第 7 页：致谢 + 附录 ============================ */
    {
      no: 7,
      blocks: [
        { t: 'h1', text: '致  谢' },
        {
          t: 'p',
          text: `时光荏苒，四年的大学生活即将画上句号。在本次毕业设计完成之际，谨向所有给予我关心、帮助和支持的老师、同学与家人表示最诚挚的感谢。`
        },
        {
          t: 'p',
          text: `首先，衷心感谢我的指导教师${advisor}老师。从选题论证、方案设计到系统实现与论文撰写，老师都给予了耐心细致的指导，提出了许多宝贵的意见。老师严谨的治学态度与认真负责的工作作风，使我受益匪浅。其次，感谢信息科学与工程学院各位老师在四年学习中的悉心教导，感谢同学们在学习和生活中给予的帮助与鼓励。最后，感谢家人一直以来对我的理解与支持，是他们的陪伴与鼓励让我能够顺利完成学业。`
        },
        { t: 'h1', text: '附录 A  主要程序代码' },
        { t: 'p', text: '附录给出了系统核心模块的部分关键代码，其余代码与工程文件随论文一并提交。' },
        {
          t: 'code',
          text: `class Detector(nn.Module):\n    def __init__(self, num_classes=2):\n        super().__init__()\n        self.backbone = build_backbone(pretrained=True)\n        self.neck = FeatureFusion(in_channels=[64, 128, 256, 512])\n        self.attention = AttentionModule(channels=128)\n        self.head = DetectionHead(num_classes)\n\n    def forward(self, x):\n        feats = self.backbone(x)\n        feats = self.neck(feats)\n        feats = self.attention(feats)\n        return self.head(feats)`
        }
      ]
    }
  ]
  return pages
}

/** 统计全文字数（不含空白） */
export function countWords(pages) {
  if (!Array.isArray(pages)) return 0
  let n = 0
  pages.forEach((pg) =>
    (pg?.blocks || []).forEach((b) => {
      if (!b) return
      if (b.t === 'table') {
        (b.rows || []).forEach((r) => (r || []).forEach((c) => (n += String(c ?? '').replace(/\s/g, '').length)))
      } else if (b.text != null) {
        n += String(b.text).replace(/\s/g, '').length
      }
    })
  )
  return n
}

/** 全文纯文本（用于下载 / 搜索） */
export function pagesToText(pages) {
  if (!Array.isArray(pages)) return ''
  const lines = []
  pages.forEach((pg) => {
    (pg?.blocks || []).forEach((b) => {
      if (!b) return
      if (b.t === 'table') {
        lines.push(b.caption || '')
        ;(b.rows || []).forEach((r) => lines.push((r || []).join('\t')))
      } else if (b.text != null) {
        lines.push(String(b.text))
      }
    })
    lines.push('')
  })
  return lines.join('\n').trim()
}

/** 生成参考文献引用文本（Citation 标签页） */
export function buildCitation(paper, style) {
  const p = paper || {}
  const author = p.author || '张明'
  const title = p.title || '本科毕业论文'
  const college = p.college || '信息科学与工程学院'
  const major = p.major || '计算机科学与技术'
  const year = '2026'
  switch (style) {
    case 'apa':
      return `${author}. (${year}). ${title} [Undergraduate thesis, Hunan Normal University]. ${college}, ${major}.`
    case 'mla':
      return `${author}. "${title}." Undergraduate Thesis, Hunan Normal University, ${year}.`
    case 'ieee':
      return `${author}, "${title}," Undergraduate Thesis, Hunan Normal University, Changsha, China, ${year}.`
    default:
      return `${author}. ${title}[D]. 长沙: 湖南师范大学, ${year}.`
  }
}