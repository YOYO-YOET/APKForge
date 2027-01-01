"""APK Forge desktop workbench. No web server, embedded web engine or shell launcher."""
from pathlib import Path
import json
import os
import sys

from PySide6.QtCore import Qt, QTimer, QLocale, QUrl, QSize
from PySide6.QtGui import QIcon, QFont, QKeySequence, QShortcut, QDesktopServices
from PySide6.QtWidgets import (
    QWidget, QMainWindow, QApplication, QLabel, QFrame, QLineEdit, QComboBox,
    QPushButton, QCheckBox, QHBoxLayout, QVBoxLayout, QStackedWidget, QPlainTextEdit,
    QTableWidget, QTableWidgetItem, QHeaderView, QAbstractItemView, QFileDialog,
    QMessageBox, QDialog, QProgressBar, QMenu, QStyle,
)

from . import __version__
from .desktop_jobs import Request, SerialQueue
from .desktop_style import Hero, Rail, Choice, Toggle, colors, sheet
from .storage import Store, ID, lock_home, write_json

ICON = Path(__file__).resolve().parents[1] / "native" / "APKForge.ico"
STATES = {
    "queued": "排队中|Queued", "running": "进行中|Running", "cancelled": "已取消|Cancelled",
    "success": "已验签|Verified", "failed": "失败|Failed", "interrupted": "已中断|Interrupted",
    "ready": "已预检|Inspected", "unsigned": "未签名|Unsigned",
    "available": "环境就绪|Available", "needs_tools": "缺少工具|Needs tools",
    "blocked": "需处理|Blocked", "ready_for_build": "可构建|Ready",
}
STAGES = {
    "正在解压源码": "Unpacking sources", "正在分析项目结构": "Scanning project",
    "正在检测构建环境": "Inspecting tools", "正在准备本地工具": "Preparing local tools",
    "正在检查本机工具启动": "Checking installed tools", "正在复检构建环境": "Rechecking tools",
    "正在检查项目依赖": "Resolving dependencies", "正在准备构建任务": "Preparing build",
    "正在编译项目": "Compiling", "正在生成 APK / AAB": "Packaging",
    "正在查找 APK / AAB": "Collecting artifacts", "正在验证 APK / AAB": "Verifying artifacts",
}


def box(parent=None, horizontal=False, margins=0, gap=10):
    layout=(QHBoxLayout if horizontal else QVBoxLayout)(parent)
    layout.setContentsMargins(margins,margins,margins,margins)
    layout.setSpacing(gap)
    return layout


def row(layout,gap=10):
    line=box(horizontal=True,gap=gap)
    layout.addLayout(line)
    return line


def card(layout,weight=0):
    frame=QFrame()
    frame.setObjectName("card")
    layout.addWidget(frame,weight)
    return box(frame,margins=20,gap=10)


def label(text, role="", wrap=False):
    widget=QLabel()
    widget.setObjectName(role)
    widget.setTextFormat(Qt.PlainText)
    widget.setWordWrap(wrap)
    widget.setText(text)
    return widget


def button(text,callback,role=""):
    widget=QPushButton(text)
    widget.setCursor(Qt.PointingHandCursor)
    widget.setObjectName(role)
    widget.clicked.connect(lambda checked=False:callback())
    return widget


def table(names,widths,multi=False):
    widget=QTableWidget(0,len(names))
    widget.setHorizontalHeaderLabels(names)
    widget.verticalHeader().hide()
    widget.verticalHeader().setDefaultSectionSize(42)
    widget.setEditTriggers(QAbstractItemView.NoEditTriggers)
    widget.setSelectionBehavior(QAbstractItemView.SelectRows)
    widget.setSelectionMode(QAbstractItemView.ExtendedSelection if multi else QAbstractItemView.SingleSelection)
    widget.setShowGrid(False)
    widget.setWordWrap(False)
    widget.setTextElideMode(Qt.ElideRight)
    widget.setHorizontalScrollBarPolicy(Qt.ScrollBarAsNeeded)
    widget.setVerticalScrollMode(QAbstractItemView.ScrollPerPixel)
    header=widget.horizontalHeader()
    header.setDefaultAlignment(Qt.AlignLeft | Qt.AlignVCenter)
    header.setHighlightSections(False)
    header.setMinimumSectionSize(50)
    for i,width in enumerate(widths):
        if width:
            header.setSectionResizeMode(i,QHeaderView.Fixed)
            widget.setColumnWidth(i,width)
        else:
            header.setSectionResizeMode(i,QHeaderView.Stretch)
    return widget


def fill(widget,i,values):
    if widget.rowCount()<=i:
        widget.setRowCount(i+1)
    for n,v in enumerate(values):
        item=widget.item(i,n)
        if item is None:
            item=QTableWidgetItem()
            widget.setItem(i,n,item)
        s=str(v)
        if item.text()!=s:
            item.setText(s)
            item.setToolTip(s)


def chosen(widget, data):
    return [data[i.row()] for i in sorted(widget.selectionModel().selectedRows(),key=lambda v:v.row()) if i.row()<len(data)]


def plain(name=""):
    widget=QPlainTextEdit()
    widget.setObjectName(name)
    widget.setReadOnly(True)
    widget.setUndoRedoEnabled(False)
    widget.setAcceptDrops(False)
    widget.setMinimumWidth(100)
    widget.setMinimumHeight(60)
    return widget


class Window(QMainWindow):
    def __init__(self,store):
        super().__init__()
        self.store=store
        self.queue=SerialQueue(store)
        self.projects=[]
        self.requests=[]
        self.history=[]
        self.environment=None
        self.config=store.home/"desktop.json"
        try:
            prefs=json.loads(self.config.read_text(encoding="utf8"))
            if not isinstance(prefs,dict):
                prefs={}
        except (OSError,ValueError):
            prefs={}
        self.prefs=prefs
        self.english=prefs.get("language", "zh" if QLocale.system().name().startswith("zh") else "en")=="en"
        self.appearance=prefs.get("theme","system")
        self.closing=False
        self.setWindowTitle("APK Forge  •  "+__version__)
        self.setWindowIcon(QIcon(str(ICON)))
        self.setAcceptDrops(True)
        self.setMinimumSize(930,680)
        self.resize(1160,790)
        self.render()
        self.timer=QTimer(self)
        self.timer.timeout.connect(self.tick)
        self.timer.start(160)
        self.shortcuts=[]
        for key,action in [("Ctrl+O",self.pick),("Ctrl+Shift+O",self.pick_folder),("Ctrl+Return",self.build_selected),
                           *[(f"Ctrl+{n+1}",lambda i=n:self.page(i)) for n in range(4)]]:
            shortcut=QShortcut(QKeySequence(key),self)
            shortcut.activated.connect(action)
            self.shortcuts.append(shortcut)
        app=QApplication.instance()
        app.styleHints().colorSchemeChanged.connect(self.system_theme)

    def t(self,text):
        a, sep, b=text.partition("|")
        return b if self.english and sep else a

    def state(self,d):
        state=d.get("state","queued")
        if state=="ready":
            state=d.get("preflight",{}).get("state",state)
        return self.t(STATES.get(state,state))

    def render(self):
        t=self.t
        previous=self.stack.currentIndex() if hasattr(self,"stack") else 0
        saved=self.values() if hasattr(self,"flavor") else {}
        selections=[self.projects.index(v) for v in self.selection()] if hasattr(self,"imports") else []
        old_task=self.tasks.currentRow() if hasattr(self,"tasks") else -1
        self.dark=self.appearance=="dark" or (self.appearance=="system" and QApplication.styleHints().colorScheme()==Qt.ColorScheme.Dark)
        self.c=colors(self.dark)
        screen=QWidget()
        screen.setObjectName("root")
        self.setCentralWidget(screen)
        self.setStyleSheet(sheet(self.c))
        body=box(screen,gap=16)
        body.setContentsMargins(26,18,26,15)
        head=row(body,10)
        logo=label("")
        logo.setPixmap(self.windowIcon().pixmap(QSize(38,38)))
        head.addWidget(logo)
        head.addWidget(label("APK Forge","brand"))
        head.addWidget(label(__version__,"tag"))
        head.addStretch(1)
        self.status=button("",lambda:self.page(1),"link")
        head.addWidget(self.status)
        head.addWidget(button("简体中文" if self.english else "English",self.language))
        self.themeButton=button(t({"light":"浅色|Light","dark":"深色|Dark"}.get(self.appearance,"跟随系统|System")),self.theme_menu)
        head.addWidget(self.themeButton)
        self.stack=QStackedWidget()
        body.addWidget(self.stack,1)
        self.project_page(saved)
        self.task_page()
        self.tools_page()
        self.history_page()
        footer=row(body)
        footer.addStretch(1)
        self.rail=Rail([t(x) for x in ("项目|Projects","任务|Tasks","环境|Tools","历史|History")],self.c)
        self.rail.selected.connect(self.page)
        footer.addWidget(self.rail)
        footer.addStretch(1)
        for i,req in enumerate(self.projects):
            self.fill_project(i,req)
        for i in selections:
            for n in range(self.imports.columnCount()):
                self.imports.item(i,n).setSelected(True)
        for i,req in enumerate(self.requests):
            self.fill_task(i,req)
        if self.requests:
            self.tasks.selectRow(old_task if old_task>=0 else len(self.requests)-1)
        self.show_tools()
        self.refresh_selection()
        self.update_status()
        self.module.setCurrentIndex(max(0,self.module.findData(saved.get("module",""))))
        self.stack.setCurrentIndex(previous)
        self.rail.select(previous,False)
        if previous==3:
            self.history_refresh()

    def project_page(self,saved):
        t=self.t
        workspace=QWidget()
        self.stack.addWidget(workspace)
        main=box(workspace,True,gap=18)
        left=box(gap=16)
        main.addLayout(left,1)
        self.hero=Hero(self.c)
        hero=box(self.hero,margins=26,gap=9)
        hero.addStretch()
        hero.addWidget(label(t("导入 Android 项目|Import an Android project"),"hero"))
        hero.addWidget(label(t("拖入源码包或文件夹，可一次选择多个项目。|Drop archives or folders here, individually or in batches."),"muted"))
        hero.addSpacing(6)
        select=row(hero)
        select.addWidget(button(t("选择源码包|Open archives"),self.pick,"primary"))
        select.addWidget(button(t("选择文件夹|Open folder"),self.pick_folder))
        select.addStretch()
        hero.addStretch()
        left.addWidget(self.hero)
        projects=card(left,1)
        heading=row(projects)
        heading.addWidget(label(t("项目列表|Projects"),"subtitle"))
        self.counter=label("0","tag")
        heading.addWidget(self.counter)
        heading.addStretch()
        heading.addWidget(button(t("全选|Select all"),lambda:self.imports.selectAll(),"link"))
        self.remove=button(t("移出列表|Remove"),self.remove_selected,"link")
        heading.addWidget(self.remove)
        self.imports=table([t(x) for x in ("项目|Project","构建工具|Toolchain","预检|Preflight")],[0,171,106],True)
        self.imports.itemSelectionChanged.connect(self.refresh_selection)
        self.imports.cellDoubleClicked.connect(lambda *_:self.details())
        self.imports.setMinimumHeight(84)
        projects.addWidget(self.imports,1)
        self.empty=QWidget()
        intro=box(self.empty,gap=8)
        intro.addStretch()
        for name,role in [(t("还没有导入项目|No projects yet"),"subtitle"),
                (t("支持 ZIP、TAR、TGZ 和项目文件夹|Choose a ZIP, TAR, TGZ or a project folder"),"muted")]:
            line=label(name,role)
            line.setAlignment(Qt.AlignCenter)
            intro.addWidget(line)
        if (Path(__file__).resolve().parents[1]/"samples/java.zip").is_file():
            intro.addWidget(button(t("试用内置 Java 工程|Try the Java sample"),self.sample,"link"),0,Qt.AlignHCenter)
        intro.addStretch()
        projects.addWidget(self.empty,1)
        action=row(projects,4)
        self.inspectBtn=button(t("预检详情|Details"),self.details,"link")
        self.repairBtn=button(t("修复预览|Preview fixes"),self.repair,"link")
        self.rollbackBtn=button(t("回滚|Discard"),self.rollback,"link")
        for b in (self.inspectBtn,self.repairBtn,self.rollbackBtn):
            action.addWidget(b)
        action.addStretch()
        self.showEnv=button(t("检查环境|Check tools"),self.inspect_selected,"link")
        action.addWidget(self.showEnv)
        sidebar=QFrame()
        sidebar.setObjectName("card")
        sidebar.setFixedWidth(316 if not self.english else 330)
        main.addWidget(sidebar)
        config=box(sidebar,margins=21,gap=10)
        config.addWidget(label(t("构建设置|Build settings"),"subtitle"))
        config.addWidget(label(t("输出格式|Output"),"muted"))
        self.format=Choice(self.c)
        self.format.addItems(["APK   ·   Debug","APK   ·   Release","AAB   ·   Debug","AAB   ·   Release"])
        self.format.setCurrentIndex(saved.get("index",0))
        config.addWidget(self.format)
        config.addWidget(label(t("应用模块|Application module"),"muted"))
        self.module=Choice(self.c)
        config.addWidget(self.module)
        config.addWidget(label(t("渠道|Product flavor"),"muted"))
        self.flavor=QLineEdit(saved.get("flavor",""))
        self.flavor.setMaxLength(64)
        self.flavor.setPlaceholderText(t("可选，例如 freeChina|Optional, e.g. freeChina"))
        config.addWidget(self.flavor)
        self.offline=Toggle(t("仅使用离线缓存|Use offline cache only"),self.c)
        self.install=Toggle(t("自动准备缺少的工具|Provision missing tools"),self.c)
        self.offline.setChecked(saved.get("offline",self.prefs.get("offline") is True))
        self.install.setChecked(saved.get("install",True))
        self.install.setEnabled(not self.offline.isChecked())
        self.offline.toggled.connect(self.offline_changed)
        config.addWidget(self.offline)
        config.addWidget(self.install)
        config.addStretch(1)
        self.hint=label(t("先预检，再确认运行 Gradle。原始文件保留在本地。|Review the preflight before running Gradle. Originals stay on this computer."),"muted",True)
        config.addWidget(self.hint)
        self.buildBtn=button(t("加入构建队列|Queue build"),self.build_selected,"primary")
        config.addWidget(self.buildBtn)

    def task_page(self):
        t=self.t
        workspace=QWidget()
        self.stack.addWidget(workspace)
        main=box(workspace,True,gap=16)
        jobs=card(main,4)
        heading=row(jobs)
        heading.addWidget(label(t("任务队列|Queue"),"subtitle"))
        heading.addStretch()
        self.stopAll=button(t("全部停止|Stop all"),self.stop_all,"link")
        heading.addWidget(self.stopAll)
        self.tasks=table([t("任务|Task"),t("状态|Status")],[0,108])
        self.tasks.itemSelectionChanged.connect(self.show_task)
        jobs.addWidget(self.tasks,1)
        controls=row(jobs)
        self.stopBtn=button(t("取消任务|Cancel"),self.cancel_task)
        self.retryBtn=button(t("重试|Retry"),self.retry,"primary")
        controls.addWidget(self.stopBtn)
        controls.addWidget(self.retryBtn)
        details=card(main,7)
        self.taskTitle=label(t("任务与日志|Build log"),"subtitle")
        self.taskTitle.setMinimumWidth(10)
        details.addWidget(self.taskTitle)
        self.stage=label("","muted")
        self.stage.setMinimumWidth(20)
        details.addWidget(self.stage)
        self.progress=QProgressBar()
        self.progress.setTextVisible(False)
        details.addWidget(self.progress)
        self.log=plain("log")
        self.log.setMaximumBlockCount(220)
        self.log.setPlaceholderText(t("运行任务后，实时输出将显示在这里。|Live output will appear here."))
        details.addWidget(self.log,1)
        self.error=label("","muted",True)
        self.error.setTextInteractionFlags(Qt.TextSelectableByMouse)
        details.addWidget(self.error)
        controls=row(details,5)
        self.copy=button(t("复制脱敏诊断|Copy diagnosis"),self.copy_diagnosis,"link")
        self.fixTask=button(t("安全修复|Safe repair"),self.fix_task,"link")
        self.jobFolder=button(t("打开目录|Open folder"),self.open_task,"primary")
        controls.addWidget(self.copy)
        controls.addWidget(self.fixTask)
        controls.addStretch()
        controls.addWidget(self.jobFolder)
        self.shown=None
        self.show_task()

    def tools_page(self):
        t=self.t
        workspace=QWidget()
        self.stack.addWidget(workspace)
        main=box(workspace,True,gap=16)
        tools=card(main,7)
        heading=row(tools)
        heading.addWidget(label(t("构建环境|Build environment"),"title"))
        heading.addStretch()
        heading.addWidget(button(t("重新检测|Inspect again"),self.check_tools,"link"))
        self.toolText=plain()
        tools.addWidget(self.toolText,1)
        controls=row(tools)
        controls.addWidget(button(t("工具目录|Tools folder"),self.open_tools))
        controls.addStretch()
        self.installBtn=button(t("安装所需工具|Install required tools"),self.install_tools,"primary")
        controls.addWidget(self.installBtn)
        models=card(main,4)
        models.addWidget(label(t("本地资源补齐|Local repair"),"subtitle"))
        models.addWidget(label(t("规则修复只向工作副本添加文件。AI 默认关闭，每次使用时单独选择。|Rules add files in a working copy. AI starts off and is opt-in for each repair."),"muted",True))
        self.modelsText=label("","muted",True)
        models.addWidget(self.modelsText)
        models.addWidget(button(t("模型目录|Models folder"),self.open_models))
        models.addSpacing(12)
        models.addWidget(label(t("缓存与隐私|Cache and privacy"),"subtitle"))
        models.addWidget(label(t("离线模式禁止工具下载，并向 Gradle 传入 --offline。项目脚本仍可自行联网。请只运行受信任的项目。|Offline mode prevents tool downloads and passes --offline to Gradle. Scripts can still use the network. Only run trusted projects."),"muted",True))
        models.addWidget(button(t("打开工作目录|Open workspace"),lambda:self.open_folder(self.store.home)))
        models.addStretch()
        models.addWidget(button(t("开源许可|Open-source licenses"),self.licenses,"link"))

    def history_page(self):
        t=self.t
        workspace=QWidget()
        self.stack.addWidget(workspace)
        main=box(workspace)
        panel=card(main,1)
        heading=row(panel)
        heading.addWidget(label(t("本地历史|Local history"),"title"))
        heading.addStretch()
        heading.addWidget(button(t("刷新|Refresh"),self.history_refresh,"link"))
        self.historyTable=table([t(x) for x in ("日期|Started","项目|Project","类型|Mode","结果|Result","用时|Time")],[190,0,112,126,98])
        self.historyTable.cellDoubleClicked.connect(lambda *_:self.history_details())
        panel.addWidget(self.historyTable,1)
        actions=row(panel)
        actions.addWidget(label(t("最近 100 条，包含预检和构建。|Latest 100 preflights and builds."),"muted"))
        actions.addStretch()
        actions.addWidget(button(t("查看报告|Report"),self.history_details))
        actions.addWidget(button(t("重新导入|Reimport"),self.reimport))
        actions.addWidget(button(t("打开目录|Open folder"),self.history_folder,"primary"))


    def save_preferences(self):
        self.prefs.update(theme=self.appearance,language="en" if self.english else "zh",
                          offline=self.offline.isChecked())
        try:
            write_json(self.config,self.prefs)
        except OSError as exc:
            self.alert(str(exc))

    def language(self):
        self.english=not self.english
        self.save_preferences()
        self.render()

    def system_theme(self,*args):
        if self.appearance=="system":
            self.render()

    def theme_menu(self):
        menu=QMenu(self)
        for mode,name in [("system","跟随系统|System"),("light","浅色|Light"),("dark","深色|Dark")]:
            item=menu.addAction(self.t(name))
            item.setData(mode)
            item.setCheckable(True)
            item.setChecked(mode==self.appearance)
        action=menu.exec(self.themeButton.mapToGlobal(self.themeButton.rect().bottomLeft()))
        if action is not None:
            self.appearance=action.data()
            self.save_preferences()
            self.render()

    def offline_changed(self,offline):
        self.install.setEnabled(not offline)
        self.save_preferences()
        self.show_tools()

    def page(self,n):
        self.stack.setCurrentIndex(n)
        self.rail.select(n)
        if n==3:
            self.history_refresh()
        if n==2:
            self.show_tools()
            if not self.environment and not any(r.kind=="check" and not r.result for r in self.requests):
                self.check_tools()

    def values(self):
        return dict(index=self.format.currentIndex(),flavor=self.flavor.text().strip(),
                    offline=self.offline.isChecked(),install=self.install.isChecked(),
                    module=self.module.currentData() or "")

    def selection(self):
        return chosen(self.imports,self.projects)

    def sample(self):
        self.add_paths([Path(__file__).resolve().parents[1]/"samples/java.zip"])

    def pick(self):
        paths,_=QFileDialog.getOpenFileNames(self,self.t("打开源码包|Open source archives"),"",
                                             "Sources (*.zip *.tar *.tar.gz *.tgz);;All files (*)")
        self.add_paths(paths)

    def pick_folder(self):
        path=QFileDialog.getExistingDirectory(self,self.t("选择项目目录|Choose a project"))
        if path:
            self.add_paths([path])

    def dragEnterEvent(self,event):
        if event.mimeData().hasUrls() and all(u.isLocalFile() for u in event.mimeData().urls()):
            self.hero.highlight=True
            self.hero.update()
            event.acceptProposedAction()

    def dragLeaveEvent(self,event):
        self.hero.highlight=False
        self.hero.update()
        event.accept()

    def dropEvent(self,event):
        self.hero.highlight=False
        self.hero.update()
        if event.mimeData().hasUrls() and all(u.isLocalFile() for u in event.mimeData().urls()):
            self.add_paths([u.toLocalFile() for u in event.mimeData().urls()])
            event.acceptProposedAction()

    def add_paths(self,paths):
        if not paths:
            return
        if self.closing or len(self.queue.pending)+len(paths)>100:
            self.alert(self.t("队列最多可等待 100 个项目。|Up to 100 pending tasks are supported."))
            return
        self.page(0)
        self.imports.clearSelection()
        for path in paths:
            self.enqueue(Request("import",Path(path).name,str(path),options=self.import_options("off")))

    def import_options(self,repair):
        return dict(offline=self.offline.isChecked(),repair=repair,
                    tools=self.install.isChecked() and not self.offline.isChecked())

    def enqueue(self,req):
        if self.closing:
            return
        if req.kind=="import":
            i=len(self.projects)
            self.projects.append(req)
            self.fill_project(i,req)
            for n in range(self.imports.columnCount()):
                self.imports.item(i,n).setSelected(True)
        self.requests.append(req)
        self.fill_task(len(self.requests)-1,req)
        self.tasks.selectRow(len(self.requests)-1)
        self.queue.add(req)
        self.refresh_selection()
        self.update_status()

    def fill_project(self,i,req):
        d=req.status()
        info=d.get("project",{})
        tools="AGP "+info["agp"] if info.get("agp") else info.get("kind","—")
        if info.get("gradle"):
            tools+="  /  "+info["gradle"]
        title=req.name
        if req.options.get("repair","off")!="off":
            title+="  ·  "+self.t("修复副本|Repaired copy")
        fill(self.imports,i,[title,tools,self.state(d)])

    def fill_task(self,i,req):
        d=req.status()
        action={"import":"预检|Check","build":"构建|Build","install":"安装|Install","check":"环境|Tools"}
        fill(self.tasks,i,[self.t(action[req.kind])+"  ·  "+req.name,self.state(d)])

    def refresh_selection(self):
        items=self.selection()
        count=len(items)
        self.counter.setText(str(len(self.projects)))
        self.empty.setVisible(not self.projects)
        self.imports.setVisible(bool(self.projects))
        self.remove.setEnabled(bool(count) and all(v.result for v in items))
        single=items[0].result if count==1 else {}
        self.inspectBtn.setEnabled(bool(single))
        self.repairBtn.setEnabled(bool(single.get("source")) and single.get("state")=="ready")
        self.rollbackBtn.setVisible(bool(single.get("repairDigest")))
        self.showEnv.setEnabled(bool(single.get("project")))
        module=self.module.currentData()
        self.module.clear()
        self.module.addItem(self.t("所有应用模块|All application modules"),"")
        for m in single.get("project",{}).get("modules",[]):
            if m.get("application"):
                self.module.addItem(m["module"],m["module"])
        self.module.setCurrentIndex(max(0,self.module.findData(module)))
        self.module.setEnabled(self.module.count()>1)
        self.buildBtn.setEnabled(bool(count) and all(
            v.result.get("state")=="ready" and not v.result.get("project",{}).get("issues")
            for v in items))
        self.buildBtn.setText(self.t("加入构建队列|Queue build")+(f"  ·  {count}" if count else ""))
        if any(v.result.get("project",{}).get("issues") or v.result.get("state")=="failed" for v in items):
            self.hint.setText(self.t("请先查看预检详情，处理已定位的问题。|Review the preflight for the blocked project."))
        elif any(v.result.get("env",{}).get("errors") for v in items):
            self.hint.setText(self.t("环境有缺项，打开「检查环境」查看所需工具。|Some tools are missing. Review Check tools before building."))
        elif count:
            self.hint.setText(self.t("按列表顺序逐个构建，所有项目共享本地缓存。|Builds run one by one and share a local cache."))
        else:
            self.hint.setText(self.t("先预检，再确认运行 Gradle。原始文件保留在本地。|Review the preflight before running Gradle. Originals stay on this computer."))

    def remove_selected(self):
        for req in reversed(self.selection()):
            if req.result:
                i=self.projects.index(req)
                self.projects.pop(i)
                self.imports.removeRow(i)
        self.refresh_selection()

    def alert(self,message):
        dialog=QMessageBox(self)
        dialog.setWindowTitle("APK Forge")
        dialog.setTextFormat(Qt.PlainText)
        dialog.setText(message)
        dialog.exec()

    def read_dialog(self,title,text,confirm="",risk=False):
        dialog=QDialog(self)
        dialog.setWindowTitle(title)
        dialog.resize(680,490)
        layout=box(dialog,margins=20,gap=14)
        layout.addWidget(label(title,"subtitle"))
        body=plain()
        body.setPlainText(text)
        layout.addWidget(body,1)
        controls=row(layout)
        controls.addStretch()
        controls.addWidget(button(self.t("取消|Cancel") if confirm else self.t("关闭|Close"),dialog.reject))
        if confirm:
            accept=button(confirm,dialog.accept,"primary")
            controls.addWidget(accept)
            if risk:
                accept.setEnabled(False)
                trust=QCheckBox(self.t("我已审查并信任所选项目|I reviewed and trust these projects"))
                controls.insertWidget(0,trust)
                trust.toggled.connect(accept.setEnabled)
        return dialog.exec()==QDialog.Accepted

    def report_text(self,d):
        t=self.t
        project=d.get("project",{})
        lines=[d.get("name","")+"   ·   "+self.state(d)]
        if project:
            lines.extend(["",project.get("kind",""),"   ·   ".join(
                name+" "+str(project[key]) for key,name in (("agp","AGP"),("gradle","Gradle"),("kotlin","Kotlin"),
                ("javaTarget","JDK"),("ndkVersion","NDK"),("cmakeVersion","CMake")) if project.get(key))])
            for module in project.get("modules",[]):
                lines.append(f'{module["module"]}    SDK {module.get("compile") or "?"}    {module.get("path","")}')
        pf=d.get("preflight",{})
        for key,heading in (("issues","阻塞项|Blocked"),("errors","问题|Issues"),("warnings","注意|Warnings"),("missing","按需安装|To install")):
            if pf.get(key):
                lines.extend(["",t(heading),*pf[key]])
        if d.get("repair"):
            lines.extend(["",t("修复差异|Repair diff"),d["repair"]])
        if d.get("diagnosis"):
            lines.extend(["",self.reason(d),d["diagnosis"].get("detail","")])
        for art in d.get("artifacts",[]):
            lines.extend(["",art["file"]+"    "+art.get("signature",""),str(art.get("package","")),"SHA-256  "+art["sha256"]])
        if d.get("sourceSHA256"):
            lines.extend(["","Source SHA-256  "+d["sourceSHA256"]])
        if pf.get("checks"):
            lines.extend(["",t("检查明细|Checks")])
            lines.extend(f'{i["key"]}    {i["state"]}    {i["detail"]}' for i in pf["checks"])
        deps=project.get("dependencies",{})
        if deps.get("declarations"):
            lines.extend(["",t("依赖声明|Dependencies"),*deps["declarations"]])
        return "\n".join(lines)

    def details(self):
        selection=self.selection()
        if len(selection)==1 and selection[0].result:
            self.read_dialog(self.t("预检详情|Preflight"),self.report_text(selection[0].result))

    def repair(self):
        items=self.selection()
        if len(items)!=1 or not items[0].result.get("source"):
            return
        source=items[0]
        dialog=QDialog(self)
        dialog.setWindowTitle(self.t("资源补齐|Resource repair"))
        dialog.resize(490,250)
        layout=box(dialog,margins=20,gap=14)
        layout.addWidget(label(self.t("预览工作副本中的新增文件|Preview additions to a copy"),"subtitle"))
        mode=Choice(self.c)
        mode.addItems([self.t("仅规则 · 不启用 AI|Rules only · AI off"),
                       "Qwen2.5 Coder 0.5B  ·  469 MiB","Qwen2.5 Coder 1.5B  ·  1.04 GiB"])
        layout.addWidget(mode)
        layout.addWidget(label(self.t("规则需 JDK 11+。如选择模型，仅在需要推理时按需下载。补齐后先核对内容，再授权构建。|Rules require JDK 11+. A selected model downloads only when needed. Review additions before authorizing a build."),"muted",True))
        controls=row(layout)
        controls.addStretch()
        controls.addWidget(button(self.t("取消|Cancel"),dialog.reject))
        controls.addWidget(button(self.t("生成预览|Preview"),dialog.accept,"primary"))
        if dialog.exec()==QDialog.Accepted:
            self.recheck(source,("rules","05","15")[mode.currentIndex()])

    def recheck(self,req,mode):
        self.imports.clearSelection()
        self.enqueue(Request("import",req.name,source=req.result["source"],options=self.import_options(mode)))

    def rollback(self):
        items=self.selection()
        if len(items)==1 and items[0].result.get("repairDigest"):
            req=items[0]
            self.remove_selected()
            self.recheck(req,"off")

    def build_selected(self):
        if not self.buildBtn.isEnabled() or self.stack.currentIndex()!=0 or self.closing:
            return
        selection=self.selection()
        opt=self.values()
        runs=[]
        for req in selection:
            d=req.result
            settings=dict(mode="Release" if opt["index"]%2 else "Debug",format="AAB" if opt["index"]>=2 else "APK",
                          flavor=opt["flavor"],module=opt["module"],offline=opt["offline"],
                          install=opt["install"] and not opt["offline"],repairDigest=d.get("repairDigest"))
            runs.append((req.name,d["source"],settings,d))
        self.authorize(runs)

    def authorize(self,runs):
        t=self.t
        text=[t("Gradle 脚本与插件可以读取、修改或上传本机文件。离线模式不能隔离脚本。请仅运行可信源码。|Gradle scripts and plugins can read, change or upload local files. Offline mode does not isolate scripts. Only build trusted sources.")]
        sdk=False
        for name,source,settings,d in runs:
            text.extend(["",name+"   ·   "+settings["format"]+" "+settings["mode"]+" "+settings.get("flavor",""),
                         d.get("sourceSHA256","")])
            if settings.get("install"):
                parts=d.get("env",{}).get("install",[])
                sdk=sdk or any(p.split(";")[0] in ("platforms","build-tools","ndk","cmake") for p in parts)
                text.append(t("按需安装官方工具|Provision official tools on demand")+"   "+", ".join(parts))
            if d.get("repair"):
                text.extend(["",d["repair"]])
        if sdk:
            text.extend(["",self.sdk_terms()])
        if not self.read_dialog(t("授权构建|Authorize builds"),"\n".join(text),
                                t("同意并构建|Accept and build") if sdk else t("确认构建|Build"),True):
            return
        for name,source,settings,d in runs:
            self.enqueue(Request("build",name,source=source,options=dict(settings,trusted=True,acceptSDK=sdk)))
        self.page(1)
        self.select_current()

    def sdk_terms(self):
        return self.t("安装 Android SDK 组件前，请阅读并接受 Google Android SDK 许可。继续即确认接受。|Read and accept the Google Android SDK license before installing SDK components. Continuing confirms acceptance.")+"\nhttps://developer.android.com/studio/terms"


    def selected_task(self):
        current=chosen(self.tasks,self.requests)
        return current[0] if current else None

    def select_current(self):
        if self.queue.current:
            self.tasks.selectRow(self.requests.index(self.queue.current))

    def stop_all(self):
        self.queue.abort()
        for i,req in enumerate(self.requests):
            self.fill_task(i,req)
        for i,req in enumerate(self.projects):
            self.fill_project(i,req)
        self.refresh_selection()
        self.update_status()
        self.show_task()

    def cancel_task(self):
        req=self.selected_task()
        if req and not req.result:
            self.queue.cancel(req)
            self.fill_task(self.requests.index(req),req)
            if req in self.projects:
                self.fill_project(self.projects.index(req),req)
            self.refresh_selection()
            self.show_task()

    def retry(self):
        r=self.selected_task()
        if not r or r.result.get("state") not in ("failed","cancelled","needs_tools"):
            return
        if r.kind=="build":
            d=next((i.result for i in self.projects if i.result.get("source")==r.source),None)
            if not d:
                self.page(0)
                self.imports.clearSelection()
                self.enqueue(Request("import",r.name,source=r.source,options=self.import_options("off")))
                return
            self.authorize([(r.name,r.source,dict(r.options),d)])
        elif r.kind=="import":
            self.page(0)
            self.imports.clearSelection()
            self.enqueue(Request("import",r.name,r.path,r.source,self.import_options(r.options.get("repair","off"))))
        else:
            self.page(2)
            self.check_tools()

    def fix_task(self):
        r=self.selected_task()
        if r and r.kind=="build" and r.source:
            self.page(0)
            self.imports.clearSelection()
            self.enqueue(Request("import",r.name,source=r.source,options=self.import_options("rules")))

    def reason(self,d):
        diagnosis=d.get("diagnosis") or {}
        if not diagnosis:
            return ""
        post="En" if self.english else ""
        location=diagnosis.get("location","")
        message=diagnosis.get("title"+post,"")
        if location:
            message+="    "+location
        if diagnosis.get("logLine"):
            message+=f'    build.log   {diagnosis["logLine"]}'
        return message+"\n"+diagnosis.get("fix"+post,"")

    def show_task(self):
        if not hasattr(self,"jobFolder"):
            return
        req=self.selected_task()
        d=req.status() if req else {}
        running=d.get("state")=="running"
        self.stopBtn.setEnabled(bool(req and not req.result))
        self.retryBtn.setEnabled(d.get("state") in ("failed","cancelled","needs_tools"))
        self.jobFolder.setEnabled(bool(d.get("id")))
        self.copy.setVisible(bool(d.get("diagnosis")))
        self.fixTask.setVisible(bool(req and req.kind=="build" and d.get("state")=="failed"))
        reason=self.reason(d)
        self.error.setVisible(bool(reason))
        if self.error.text()!=reason:
            self.error.setText(reason)
        if req:
            title=self.state(d)+"   ·   "+req.name
            self.taskTitle.setText(self.taskTitle.fontMetrics().elidedText(title, Qt.ElideMiddle, max(260,self.log.width()-10)))
            self.taskTitle.setToolTip(title)
        else:
            self.taskTitle.setText(self.t("任务与日志|Build log"))
        part=d.get("download") or {}
        value,total=(part.get("done",0),part.get("total",0)) if part else (d.get("tasks",0),d.get("total",0))
        self.progress.setVisible(running)
        if running:
            self.progress.setRange(0,1000 if total else 0)
            if total:
                self.progress.setValue(min(1000,int(1000*value/total)))
        stage=d.get("stage","")
        if self.english:
            stage=STAGES.get(stage,stage) if running else self.state(d) if d else ""
        detail=stage
        if part:
            detail=f'{part.get("part","")}   {value/1048576:.1f} / {total/1048576:.1f} MiB'
        elif total:
            detail+=f'   {value}/{total}'
        if d.get("elapsed"):
            detail+=f'    ·    {d["elapsed"]:.1f} s'
        if d.get("cached"):
            detail+="    ·    "+self.t("缓存|Cached")+" "+str(d["cached"])
        if d.get("current"):
            detail+="    "+d["current"]
        self.stage.setText(self.stage.fontMetrics().elidedText(detail,Qt.ElideMiddle,max(285,self.log.width()-10)))
        self.stage.setToolTip(detail)
        lines=d.get("lines",[])
        key=(id(req),len(lines),lines[-1] if lines else "",d.get("state"))
        if self.shown!=key:
            sc=self.log.verticalScrollBar()
            old=sc.value()
            follow=self.shown is None or self.shown[0]!=key[0] or old>=sc.maximum()-2
            self.log.setPlainText("\n".join(lines))
            sc.setValue(sc.maximum() if follow else min(sc.maximum(),old))
            self.shown=key

    def copy_diagnosis(self):
        req=self.selected_task()
        if req:
            diagnosis=req.status().get("diagnosis") or {}
            summary=diagnosis.get("shareEn" if self.english else "shareZh")
            if summary:
                QApplication.clipboard().setText(summary)
                self.alert(self.t("诊断已复制，不含项目路径或原始日志。|Copied without project paths or raw logs."))

    def open_folder(self,folder):
        try:
            folder=Path(folder)
            if not folder.resolve().is_relative_to(self.store.home) or not folder.is_dir():
                raise ValueError("Folder unavailable / 目录不可用")
            if not QDesktopServices.openUrl(QUrl.fromLocalFile(str(folder))):
                self.alert(str(folder))
        except (ValueError,OSError) as exc:
            self.alert(str(exc))

    def open_report(self,key):
        if key and ID.fullmatch(key):
            directory=self.store.output/key
            if (directory/"apk").is_dir():
                directory=directory/"apk"
            self.open_folder(directory)

    def open_task(self):
        r=self.selected_task()
        if r:
            self.open_report(r.status().get("id"))

    def inspect_selected(self):
        items=self.selection()
        if len(items)==1:
            self.environment=items[0].result
            self.page(2)
            self.check_tools()

    def check_tools(self):
        context=self.environment or {}
        self.enqueue(Request("check",context.get("name","Android"),options=dict(project=context.get("project"))))

    def show_tools(self):
        t=self.t
        report=self.environment or {}
        env=report.get("env",{})
        self.installBtn.setEnabled(bool(env.get("install")) and not self.offline.isChecked())
        if not env:
            self.toolText.setPlainText(t("检测本机工具中…|Inspecting local tools…"))
        else:
            keys=[("jdk","JDK"),("sdk","Android SDK"),("launcher","Gradle"),("compiler","Java toolchain")]
            lines=[report.get("name","Android")+"   ·   "+t("可用空间|Free space")+"   "+str(env["free"])+" MiB"]
            for key,name in keys:
                if key=="compiler" and not env.get(key):
                    continue
                version=env.get("java") if key=="jdk" else env.get("gradle") if key=="launcher" else ""
                lines.extend(["",name+" "+str(version or ""),env.get(key) or t("未找到|Not found")])
            lines+=["","SDK  "+", ".join(env.get("platforms",[])),"Build Tools  "+", ".join(env.get("tools",[]))]
            for name in ("ndk","cmake"):
                requested=report.get("project",{}).get(name+"Version")
                if requested:
                    lines.append(name.upper()+"  "+requested)
            if env.get("install"):
                lines.extend(["",t("按需安装|To install"),*env["install"]])
            lines.extend(["",*env.get("errors",[]),*env.get("warnings",[])])
            self.toolText.setPlainText("\n".join(lines))
        files=self.store.home/"models"
        self.modelsText.setText("\n".join(
            "Qwen "+ver+"B    ·    "+(t("已缓存|Cached") if (files/(k+".gguf")).is_file() else t("未下载|Not downloaded"))
            for k,ver in (("05","0.5"),("15","1.5"))))

    def install_tools(self):
        if self.offline.isChecked() or not self.environment:
            return
        tasks=self.environment.get("env",{}).get("install",[])
        if not tasks:
            return
        description="\n".join(tasks)
        if any(v.split(";")[0] in ("platforms","build-tools","ndk","cmake") for v in tasks):
            description+="\n\n"+self.sdk_terms()
        if self.read_dialog(self.t("安装构建工具|Install tools"),description,self.t("同意并安装|Accept and install")):
            self.enqueue(Request("install",self.environment.get("name","Android"),
                                 options=dict(project=self.environment.get("project"),acceptSDK=True)))
            self.page(1)

    def open_tools(self):
        root=self.store.home/"tools"
        root.mkdir(exist_ok=True)
        self.open_folder(root)

    def open_models(self):
        root=self.store.home/"models"
        root.mkdir(exist_ok=True)
        self.open_folder(root)

    def licenses(self):
        root=Path(__file__).resolve().parents[1]
        file=root/"NOTICE.md"
        if not file.exists():
            file=root/"native"/"NOTICE.md"
        if file.exists():
            self.read_dialog(self.t("开源许可|Open-source licenses"),file.read_text(encoding="utf8"))

    def history_refresh(self):
        self.history=self.store.history()
        self.historyTable.setRowCount(0)
        for i,d in enumerate(self.history):
            fill(self.historyTable,i,[(d.get("started") or "")[:19].replace("T"," "),d.get("name",""),
                                      d.get("mode") or self.t("预检|Preflight"),self.state(d),str(d.get("elapsed") or 0)+" s"])
        if self.history:
            self.historyTable.selectRow(0)

    def historical(self):
        selection=chosen(self.historyTable,self.history)
        if selection:
            try:
                return self.store.report(selection[0]["id"])
            except (OSError,ValueError) as exc:
                self.alert(str(exc))
        return {}

    def history_details(self):
        report=self.historical()
        if report:
            self.read_dialog(self.t("任务报告|Task report"),self.report_text(report))

    def reimport(self):
        report=self.historical()
        if report.get("source"):
            self.page(0)
            self.imports.clearSelection()
            self.enqueue(Request("import",report["name"],source=report["source"],options=self.import_options("off")))

    def history_folder(self):
        self.open_report(self.historical().get("id"))

    def update_status(self):
        count=len(self.queue.pending)+int(self.queue.current is not None)
        self.status.setText((self.t("队列|Queue")+"   "+str(count)) if count else self.t("本地工作区|Local workspace"))
        self.stopAll.setEnabled(bool(count))

    def tick(self):
        done=self.queue.advance()
        if done:
            self.fill_task(self.requests.index(done),done)
            if done in self.projects:
                self.fill_project(self.projects.index(done),done)
                self.refresh_selection()
            if done.kind in ("install","check") and done.result.get("env"):
                self.environment=done.result
                self.show_tools()
            if done.kind=="build" and done.result.get("env"):
                self.environment=done.result
            if self.stack.currentIndex()==3:
                self.history_refresh()
            self.update_status()
            if self.closing and not self.queue.current:
                self.close()
                return
            if self.selected_task()==done and self.queue.current and done.result.get("state")!="failed":
                self.select_current()
            if done.kind=="import" and done.options.get("repair","off")!="off" and not self.closing:
                self.read_dialog(self.t("修复预览|Review fixes"),self.report_text(done.result))
        active=self.queue.current
        if active:
            self.fill_task(self.requests.index(active),active)
            if active in self.projects:
                self.fill_project(self.projects.index(active),active)
        if active or done:
            self.show_task()

    def closeEvent(self,event):
        if self.queue.current:
            event.ignore()
            if not self.closing and QMessageBox.question(self,"APK Forge",self.t("取消队列并退出？|Cancel pending work and quit?"),
                  QMessageBox.Yes|QMessageBox.No,QMessageBox.No)==QMessageBox.Yes:
                self.closing=True
                self.setEnabled(False)
                self.queue.abort()
            return
        self.timer.stop()
        self.queue.close()
        event.accept()


def run():
    app=QApplication(sys.argv[:1])
    app.setApplicationName("APK Forge")
    app.setOrganizationName("YOET")
    app.setStyle("Fusion")
    if os.name=="nt":
        app.setFont(QFont("Microsoft YaHei UI",10))
    store=Store()
    try:
        lock=lock_home(store.home)
    except RuntimeError as exc:
        QMessageBox.information(None,"APK Forge",str(exc))
        return 1
    try:
        store.recover()
        window=Window(store)
        window.show()
        if len(sys.argv)>1:
            window.add_paths(sys.argv[1:])
        return app.exec()
    finally:
        lock.close()

