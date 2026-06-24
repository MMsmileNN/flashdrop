#!/bin/bash

# 切换到脚本所在目录，避免从 Finder 双击时工作目录不正确
cd "$(dirname "$0")" || exit 1

# 启动 FlashDrop Web 服务
npm run mock
