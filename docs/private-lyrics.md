# 自用渲染器构建（路线 A）

把完整上游仓库存放在本仓库**外**，保留所有版权文件：

```
git clone https://github.com/YAQMC/amll-android ../amll-android
git -C ../amll-android checkout --detach 1a3e2c413af96001b0e2c01684e60437ba1438c2
./gradlew -PprivateAmllDir="$(cd ../amll-android && pwd)" :app:assembleDebug
```

R1 `LICENSE-NOTICE.md` 明确暂按 AGPL-3.0-only；此修订没有独立根 LICENSE。本地构建不改包名/签名，不发布。私用二进制需要 API26+；普通构建保留 API24+ 和原生歌词工具。若想保持同一 APK minSdk24，应先完成 R1 低版本 API 审计，而不是强行覆盖 manifest。私用版本同步歌词可点行跳转，同步歌词直接使用上游 AMLLPlayer，倍速及减少效果均不回退。未定时文本、空状态与选词分享由私用页处理。公开 CI 兼容性作业只编译与测试，不上传私用 APK。
