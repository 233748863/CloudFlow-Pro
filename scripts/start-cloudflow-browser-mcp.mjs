import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { join } from 'node:path';

const localData = process.env.LOCALAPPDATA;
if (!localData) throw new Error('缺少 LOCALAPPDATA，无法定位 CloudFlow Pro 的独立浏览器配置。');

const maxiDirectory = join(localData, 'Programs', 'maxi-desktop');
const maxiExecutable = join(maxiDirectory, '码栖.exe');
const maxiArchive = join(maxiDirectory, 'resources', 'app.asar');
if (!existsSync(maxiExecutable) || !existsSync(maxiArchive)) {
  throw new Error('未找到码栖桌面版的浏览器工具。');
}

const chromeExecutable = [process.env.ProgramFiles, process.env['ProgramFiles(x86)'], localData]
  .filter(Boolean)
  .map(directory => join(directory, 'Google', 'Chrome', 'Application', 'chrome.exe'))
  .find(existsSync);
if (!chromeExecutable) throw new Error('未找到 Google Chrome。');

const browserTool = spawn(maxiExecutable, [join(maxiArchive, 'dist-electron', 'external-browser-mcp.mjs')], {
  env: {
    ...process.env,
    ELECTRON_RUN_AS_NODE: '1',
    MAXI_EXTERNAL_BROWSER_CDP_URL: '',
    MAXI_EXTERNAL_BROWSER_PATH: chromeExecutable,
    MAXI_EXTERNAL_BROWSER_PROFILE: join(localData, 'CloudFlowPro', 'OnlineAcceptance', 'ChromeProfile'),
  },
  stdio: ['pipe', 'inherit', 'inherit'],
  windowsHide: true,
});

browserTool.stdin.on('error', () => browserTool.kill());
process.stdin.pipe(browserTool.stdin);
process.stdin.once('end', () => browserTool.kill());

browserTool.once('error', error => {
  console.error(`启动 CloudFlow Pro 验收浏览器工具失败：${error.message}`);
  process.stdin.pause();
  process.exitCode = 1;
});
browserTool.once('exit', code => {
  process.stdin.unpipe(browserTool.stdin);
  process.stdin.pause();
  process.exitCode = process.stdin.readableEnded ? 0 : (code ?? 1);
});
