[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Manifest,
    [Parameter(Mandatory)][string]$ResultPath,
    [switch]$Execute
)
$ErrorActionPreference = 'Stop'
$AllowedRoots = @('D:\CloudFlowPro','D:\CloudFlowProCache','D:\CloudFlowProValidation','D:\API','D:\API-audit-port','D:\RetryProxy','D:\retry')
$Cutoff = [datetime]'2026-11-01T00:00:00'
$Candidates = @(Get-Content -LiteralPath $Manifest -Raw | ConvertFrom-Json)
$Processes = @(Get-CimInstance Win32_Process)
$Checked = [Collections.Generic.List[object]]::new()
$RepoFiles = @{}
foreach ($Candidate in $Candidates) {
    $Absolute = [IO.Path]::GetFullPath([string]$Candidate.path).TrimEnd('\')
    $Root = @($AllowedRoots | Where-Object { $Absolute -eq $_ -or $Absolute.StartsWith($_ + '\',[StringComparison]::OrdinalIgnoreCase) })
    if ($Root.Count -ne 1) { throw "目标不在已核实范围：$Absolute" }
    if ($Absolute -eq $Root[0] -and $Absolute -ne 'D:\CloudFlowProValidation') { throw "拒绝删除项目或缓存根：$Absolute" }
    if (-not (Test-Path -LiteralPath $Absolute)) { continue }
    $Item = Get-Item -LiteralPath $Absolute -Force
    $Ancestor = $Item
    while ($null -ne $Ancestor) {
        if ($Ancestor.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "拒绝目录链接：$($Ancestor.FullName)" }
        $Ancestor = if ($Ancestor -is [IO.FileInfo]) { $Ancestor.Directory } else { $Ancestor.Parent }
    }
    $Items = [Collections.Generic.List[object]]::new()
    $Pending = [Collections.Generic.Stack[object]]::new()
    $Pending.Push($Item)
    while ($Pending.Count -gt 0) {
        $Current = $Pending.Pop()
        if ($Current.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "拒绝目录内链接：$($Current.FullName)" }
        if ($Current.Name -in @('.git','.hg','.svn')) { throw "拒绝版本库：$($Current.FullName)" }
        if ($Current -is [IO.DirectoryInfo]) {
            foreach ($Child in $Current.EnumerateFileSystemInfos()) { $Pending.Push($Child) }
        } else {
            if ($Current.LastWriteTime -ge $Cutoff) { throw "保护11月当前文件：$($Current.FullName)" }
            $Items.Add($Current)
        }
    }
    $Repo = if ($Item.PSIsContainer) { $Item } else { $Item.Directory }
    while ($null -ne $Repo -and -not (Test-Path -LiteralPath (Join-Path $Repo.FullName '.git'))) { $Repo = $Repo.Parent }
    if ($null -ne $Repo) {
        $RepoRoot = $Repo.FullName
        if (-not $RepoFiles.ContainsKey($RepoRoot)) {
            $Tracked = @(& git -C $RepoRoot -c core.quotepath=false ls-files)
            if ($LASTEXITCODE -ne 0) { throw "无法读取受控边界：$RepoRoot" }
            $RepoFiles[$RepoRoot] = $Tracked
        }
        $Relative = $Absolute.Substring($RepoRoot.Length + 1).Replace('\','/')
        if (@($RepoFiles[$RepoRoot] | Where-Object { $_ -eq $Relative -or $_.StartsWith($Relative + '/') }).Count) { throw "保护受控文件：$Absolute" }
    }
    $Uses = @($Processes | Where-Object {
        $_.ProcessId -ne $PID -and ($_.ExecutablePath -like "$Absolute*" -or ($_.CommandLine -and $_.CommandLine.IndexOf($Absolute,[StringComparison]::OrdinalIgnoreCase) -ge 0))
    })
    if ($Uses.Count) { throw "目标仍被进程引用：$Absolute；$($Uses.ProcessId -join ',')" }
    [long]$Bytes = ($Items | Measure-Object -Property Length -Sum).Sum
    $Checked.Add([pscustomobject]@{path=$Absolute;files=$Items.Count;bytes=$Bytes;reason=$Candidate.reason;deleted=$false})
}
[long]$Before = (Get-PSDrive D).Free
$Record = [ordered]@{at=(Get-Date -Format o);execute=[bool]$Execute;beforeFreeBytes=$Before;afterFreeBytes=$Before;targets=@($Checked);status='PREVIEW';spaceDifferenceAttributedToProject=$false}
$Record | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $ResultPath -Encoding utf8
if ($Execute) {
    $Record.status='DELETING'
    foreach ($Entry in $Checked) {
        Remove-Item -LiteralPath $Entry.path -Recurse -Force
        if (Test-Path -LiteralPath $Entry.path) { throw "删除不完整：$($Entry.path)" }
        $Entry.deleted=$true
        $Record | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $ResultPath -Encoding utf8
    }
    $Record.status='COMPLETED'
    $Record.afterFreeBytes=(Get-PSDrive D).Free
    $Record | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $ResultPath -Encoding utf8
}
[pscustomobject]@{status=$Record.status;targets=$Checked.Count;files=($Checked | Measure-Object files -Sum).Sum;logicalBytes=($Checked | Measure-Object bytes -Sum).Sum;beforeFreeBytes=$Before;afterFreeBytes=$Record.afterFreeBytes} | ConvertTo-Json -Compress
