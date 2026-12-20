# AutoMix：相邻歌曲的过渡，不是音轨分离或生成混编

调研范围为公开实现与论文入口，不代表穷尽全网。Mixxx 的 [Auto DJ 手册](https://manual.mixxx.org/2.3/en/chapters/djing_with_mixxx.html) 区分 intro/outro 对齐与双盘等响过渡；[rdircio/autodj](https://github.com/rdircio/autodj) 探索半拍/倍拍、进出点和低频交换；[midiAutoDJ](https://github.com/budul100/midiAutoDJ) 在大速度差时转回不变速淡入。三者并不意味着必须复制桌面脚本。近期 [Beat This! Live](https://github.com/CPJKU/beat_this_live) 做在线节拍/强拍估计，不是完整的转场器。未在 Android 上验证权重的延迟、耗电或跨流派效果，本次不打包它。没有引入上述项目代码、权重或新运行时依赖。

实现：固定本次歌曲尾部的参考窗口，而不是用不断缩短的剩余时间重新选择较短的强拍。配对出点与入点，在配置的窗口、速度和来曲长度内，权衡乐句长度、已有 intro cue 与来曲人声占用；不选跳过已检测首句的入点。只有两端置信度与强拍足够才变速。入点人声估计只是一种启发式，不是人声分离。局部可用立体声 PCM 时连续混合原声与高通分量、双声道共用 sample-peak 增益；不是 true-peak 或 LUFS 母带处理。网络、节电或预渲染不及用时仍降级到双盘淡入，按经过时间推进增益。同专辑保护、手动固定过渡与无缝模式不变。
