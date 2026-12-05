# Java-Selenium-Tool

## 说明
基于 Selenium WebDriver 的浏览器自动化工具集，包含 ChromeDriver 创建（支持无头模式和代理）、随机 User-Agent 池、IP 代理可用性检测、URL 参数解析等功能。适用于爬虫场景下的反爬应对和浏览器自动化操作。

## 核心类
| 类名 | 职责 |
|------|------|
| WebDriverTools | 创建 ChromeDriver（无头/有头模式、代理支持）、killChromeDriver |
| SpiderProxyTools | 随机 UA、IP 整数互转、代理可用性检测、URL 参数解析 |

## 依赖中间件
- Chrome 浏览器 + chromedriver（需预先安装）

## 快速运行
```bash
# 确保 chromedriver 在 PATH 中，Mac 路径: /usr/local/bin/chromedriver
# 编译
mvn compile
# 运行测试
mvn test -Pdev
```

## 关键代码路径
- Driver: src/main/java/.../WebDriverTools.java
- Proxy: src/main/java/.../SpiderProxyTools.java
