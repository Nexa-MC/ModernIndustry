# MI（现代工业）maven 仓库

本分支只放发布好的 `mi-api` 制品，由 `.github/workflows/publish-api.yml` 在推送 `api-v<版本>` 标签时写入。

```groovy
repositories {
    maven { url = 'https://raw.githubusercontent.com/Nexa-MC/ModernIndustry/maven' }
}
dependencies {
    compileOnly 'io.github.muxue1230.mi:mi-api:0.3.0'
}
```

变更记录见 main 分支的 CHANGELOG-api.md。
