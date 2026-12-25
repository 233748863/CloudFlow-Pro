param([ValidateSet('Cleanup','F5','H2','H3','Delivery')][string]$Scope='Cleanup')
$ErrorActionPreference='Stop'
$ProjectRoot=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$Documents=@{
    Cleanup=@('docs/design/D盘过期构建清理-20261105.md')
    F5=@('docs/design/F5-比价视角与手机明细设计-20261015.md','docs/design/F5-全项验收映射-20261012.md')
    H2=@('docs/design/H2-全项统一核定-20261007.md','docs/design/H2-当前版本绩效周期验收-20261006.md')
    H3=@('docs/design/H3-团队业绩与HR页面统一复核-20261010.md','docs/design/H3-提成核定入薪统一复核-20261011.md')
    Delivery=@('cloudflow-backend/docs/backend-quality-refactor-20261103-d-summary.md')
}
Write-Output '历史归档读取：旧构建和独立测试原材料已清理，未重新校验；以下原结论仅限原日期与范围，不表示当前验收通过。'
foreach($Relative in $Documents[$Scope]) {
    $Path=Join-Path $ProjectRoot $Relative
    if(-not(Test-Path -LiteralPath $Path -PathType Leaf)){throw "归档文档缺失：$Relative"}
    Write-Output "归档来源：$Relative"
    Get-Content -LiteralPath $Path -Raw -Encoding utf8
}
