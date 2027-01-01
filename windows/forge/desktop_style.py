"""Small native Qt components shared by the project, task, tools and history pages."""
import math
from PySide6.QtCore import Qt, QSize, QRectF, QPointF, QEasingCurve, QVariantAnimation, Signal
from PySide6.QtGui import QColor, QPainter, QPen, QLinearGradient, QPolygonF, QFont, QIcon, QPixmap
from PySide6.QtWidgets import QWidget, QHBoxLayout, QPushButton, QStyle, QComboBox, QCheckBox


def colors(dark):
    if dark:
        return dict(bg="#0e181c", card="#19262b", ink="#f3fbfa", sub="#aec2c6",
                    line="#304349", tint="#213b3d", accent="#89ead5", hover="#a0f4e1",
                    button="#0b302b", disabled="#36464b", disabledInk="#a2b5ba",
                    start="#113c3d", end="#164944", art="#66c9b6", glaze="#396563",
                    input="#122126", danger="#ffa8a0", log="#0b161c", track="#213338")
    return dict(bg="#eff5f4", card="#ffffff", ink="#132526", sub="#55696a",
                line="#dbe7e6", tint="#e2f5f0", accent="#007563", hover="#006254",
                button="#ffffff", disabled="#e6edeb", disabledInk="#788d8a",
                start="#d6f5ed", end="#bceade", art="#079580", glaze="#f5fffc",
                input="#f5f9f8", danger="#b53639", log="#10232a", track="#f8fcfb")


def sheet(c):
    return """
QWidget { color:%(ink)s; font-size:14px; }
QWidget#root, QDialog, QMessageBox { background:%(bg)s; }
QLabel { background:transparent; border:0; }
QLabel#brand { font-size:20px; font-weight:700; }
QLabel#title { font-size:23px; font-weight:700; }
QLabel#hero { font-size:26px; font-weight:700; }
QLabel#subtitle { font-size:17px; font-weight:650; }
QLabel#muted { color:%(sub)s; font-size:13px; }
QLabel#small { color:%(sub)s; font-size:12px; }
QLabel#tag { color:%(accent)s; font-size:12px; font-weight:600; background:%(tint)s; border-radius:12px; padding:5px 11px; }
QFrame#card { background:%(card)s; border:1px solid %(line)s; border-radius:21px; }
QFrame#divider { background:%(line)s; max-height:1px; }
QPushButton { color:%(ink)s; background:%(card)s; border:1px solid %(line)s; padding:8px 16px; border-radius:15px; font-weight:550; min-height:18px; }
QPushButton:hover { background:%(tint)s; border-color:%(art)s; }
QPushButton:pressed { background:%(line)s; }
QPushButton#primary { background:%(accent)s; color:%(button)s; padding:11px 18px; border-radius:18px; border:0; font-weight:650; }
QPushButton#primary:hover { background:%(hover)s; }
QPushButton#primary:pressed { background:%(art)s; }
QPushButton#link { background:transparent; color:%(accent)s; padding:6px 9px; border:0; border-radius:10px; }
QPushButton#link:hover { background:%(tint)s; }
QPushButton#nav { background:transparent; border:1px solid transparent; color:%(sub)s; font-size:14px; padding:8px 4px; border-radius:21px; }
QPushButton#nav:checked { color:%(accent)s; font-weight:700; }
QPushButton:focus, QPushButton#nav:focus, QLineEdit:focus, QComboBox:focus { border:1px solid %(art)s; }
QPushButton:disabled, QPushButton#primary:disabled { background:%(disabled)s; color:%(disabledInk)s; border-color:transparent; }
QPushButton#link:disabled { background:transparent; color:%(disabledInk)s; }
QLineEdit, QComboBox { background:%(input)s; border:1px solid %(line)s; border-radius:12px; padding:7px 11px; min-height:20px; selection-background-color:%(accent)s; selection-color:%(button)s; }
QComboBox::drop-down { border:none; width:26px; }
QComboBox QAbstractItemView, QMenu { background:%(card)s; selection-background-color:%(tint)s; selection-color:%(ink)s; border:1px solid %(line)s; }
QCheckBox { spacing:9px; min-height:25px; }
QCheckBox::indicator { width:18px; height:18px; }
QTableWidget { background:transparent; border:0; gridline-color:transparent; outline:none; selection-background-color:%(tint)s; selection-color:%(ink)s; }
QTableWidget::item { padding:4px; border:0; border-bottom:1px solid %(line)s; }
QTableWidget::item:hover { background:%(input)s; }
QHeaderView { background:transparent; }
QHeaderView::section { background:%(card)s; color:%(sub)s; border:0; padding:6px; font-size:12px; }
QPlainTextEdit { background:%(input)s; border-radius:14px; border:1px solid %(line)s; padding:12px; selection-background-color:%(accent)s; selection-color:%(button)s; }
QPlainTextEdit#log { background:%(log)s; color:#cfe9df; border:0; font-family:Consolas,monospace; font-size:13px; }
QProgressBar { border:none; background:%(line)s; max-height:5px; min-height:5px; border-radius:2px; }
QProgressBar::chunk { background:%(accent)s; border-radius:2px; }
QScrollBar:vertical { width:8px; background:transparent; }
QScrollBar::handle:vertical { background:%(line)s; min-height:23px; border-radius:4px; }
QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical { height:0px; }
QToolTip { color:%(ink)s; background:%(card)s; border:1px solid %(line)s; padding:7px; }
""" % c


def rounded(p, rect, a, b):
    gradient=QLinearGradient(rect.topLeft(), rect.bottomRight())
    gradient.setColorAt(0,QColor(a))
    gradient.setColorAt(1,QColor(b))
    p.setPen(Qt.NoPen)
    p.setBrush(gradient)
    p.drawRoundedRect(rect, min(24,rect.height()/2), min(24,rect.height()/2))


class Choice(QComboBox):
    def __init__(self,c):
        super().__init__()
        self.c=c

    def paintEvent(self,event):
        super().paintEvent(event)
        p=QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        p.setPen(QPen(QColor(self.c["sub"]),1.7,Qt.SolidLine,Qt.RoundCap,Qt.RoundJoin))
        p.translate(self.width()-18,self.height()/2)
        p.drawPolyline(QPolygonF([QPointF(-4,-2),QPointF(0,2),QPointF(4,-2)]))


class Toggle(QCheckBox):
    def __init__(self,text,c):
        super().__init__(text)
        self.c=c
        self.setCursor(Qt.PointingHandCursor)
        self.setStyleSheet("QCheckBox::indicator { width:36px; height:22px; background:transparent; border:none; }")

    def paintEvent(self,event):
        super().paintEvent(event)
        p=QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        p.setPen(Qt.NoPen)
        p.setOpacity(1 if self.isEnabled() else .5)
        active=self.isEnabled() and self.isChecked()
        y=(self.height()-20)/2
        p.setBrush(QColor(self.c["accent"] if active else self.c["disabledInk"]))
        p.drawRoundedRect(QRectF(0,y,35,20),10,10)
        p.setBrush(QColor(self.c["button"] if active else "#ffffff"))
        p.drawEllipse(QPointF(25 if active else 10,y+10),7,7)


def nav_icon(index,color):
    pix=QPixmap(48,48)
    pix.fill(Qt.transparent)
    pix.setDevicePixelRatio(2)
    p=QPainter(pix)
    p.setRenderHint(QPainter.Antialiasing)
    p.setPen(QPen(QColor(color),1.85,Qt.SolidLine,Qt.RoundCap,Qt.RoundJoin))
    if index==0:
        for x in (3,14):
            for y in (3,14):
                p.drawRoundedRect(QRectF(x,y,7,7),2,2)
    elif index==1:
        p.drawRoundedRect(QRectF(3,3,18,18),5,5)
        p.drawPolyline(QPolygonF([QPointF(8,8),QPointF(12,12),QPointF(8,16)]))
        p.drawLine(13,16,16,16)
    elif index==2:
        for y,x in ((6,8),(12,16),(18,10)):
            p.drawLine(3,y,x-3,y)
            p.drawLine(x+3,y,21,y)
            p.drawEllipse(QPointF(x,y),2,2)
    else:
        p.drawEllipse(QPointF(12,12),9,9)
        p.drawLine(12,7,12,12)
        p.drawLine(12,12,16,14)
    p.end()
    return QIcon(pix)


class Hero(QWidget):
    """Vector glass parcel. No web view, foreground timer or raster animation."""
    def __init__(self, c):
        super().__init__()
        self.c=c
        self.highlight=False
        self.setMinimumHeight(185)

    def paintEvent(self, event):
        p=QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        r=QRectF(self.rect()).adjusted(1,1,-1,-1)
        c=self.c
        rounded(p,r,c["start"],c["end"])
        p.setClipRect(r)
        if self.highlight:
            p.setBrush(Qt.NoBrush)
            p.setPen(QPen(QColor(c["accent"]),2.5,Qt.DashLine))
            p.drawRoundedRect(r.adjusted(3,3,-3,-3),21,21)
        if self.width()<488:
            return
        p.translate(self.width()-max(110,self.width()*.19), self.height()*.5)
        scale=min(1.22,(self.width()-358)/235,self.height()/209)
        p.scale(scale,scale)
        art=QColor(c["art"])
        for radius in (93,116,140,170):
            art.setAlpha(42)
            p.setBrush(Qt.NoBrush)
            p.setPen(QPen(art,1))
            p.drawEllipse(QPointF(),radius,radius)
        for x,y,s in [(77,-65,4),(-86,35,3),(110,32,3),(-77,-73,2)]:
            p.setBrush(QColor(c["art"]))
            p.setPen(Qt.NoPen)
            p.drawEllipse(QPointF(x,y),s,s)
        def face(vertices, color, opacity):
            shade=QColor(color)
            shade.setAlpha(opacity)
            p.setBrush(shade)
            p.setPen(QPen(QColor(c["glaze"]),1.6,Qt.SolidLine,Qt.RoundCap,Qt.RoundJoin))
            p.drawPolygon(QPolygonF([QPointF(x,y) for x,y in vertices]))
        for y in (36,24):
            face([(-59,y),(0,y-29),(59,y),(0,y+30)],c["art"],50)
        face([(-58,-27),(0,2),(0,54),(-58,24)],c["art"],195)
        face([(0,2),(58,-27),(58,24),(0,54)],c["accent"],230)
        face([(-58,-27),(0,-56),(58,-27),(0,2)],c["glaze"],205)
        face([(-35,-39),(-23,-45),(35,-16),(23,-10)],c["art"],184)
        face([(23,-10),(35,-16),(35,5),(23,11)],c["glaze"],185)
        p.setPen(QPen(QColor(c["glaze"]),5,Qt.SolidLine,Qt.RoundCap))
        p.drawLine(-44,14,-29,21)


class Rail(QWidget):
    selected=Signal(int)

    def __init__(self, labels, c):
        super().__init__()
        self.c=c
        self.setFixedSize(486,56)
        self.buttons=[]
        self.position=0.
        self.icons=[[nav_icon(i,c[key]) for key in ("sub","accent")] for i in range(len(labels))]
        layout=QHBoxLayout(self)
        layout.setContentsMargins(6,6,6,6)
        layout.setSpacing(0)
        for n,text in enumerate(labels):
            button=QPushButton(text,self)
            button.setObjectName("nav")
            button.setCheckable(True)
            button.setFixedHeight(44)
            button.clicked.connect(lambda checked=False,i=n:self.selected.emit(i))
            button.setCursor(Qt.PointingHandCursor)
            button.setAccessibleName(text)
            layout.addWidget(button,1)
            self.buttons.append(button)
        self.animation=QVariantAnimation(self)
        self.animation.setEasingCurve(QEasingCurve.OutCubic)
        self.animation.valueChanged.connect(self.move_lens)

    def move_lens(self, value):
        self.position=float(value)
        self.update()

    def select(self, n, animate=True):
        for i,b in enumerate(self.buttons):
            b.setChecked(n==i)
            b.setIcon(self.icons[i][int(i==n)])
            b.setIconSize(QSize(19,19))
        self.animation.stop()
        if animate and self.style().styleHint(QStyle.SH_Widget_Animate):
            self.animation.setStartValue(self.position)
            self.animation.setEndValue(float(n))
            self.animation.setDuration(min(350,185+int(67*abs(n-self.position))))
            self.animation.start()
        else:
            self.move_lens(n)

    def paintEvent(self, event):
        p=QPainter(self)
        p.setRenderHint(QPainter.Antialiasing)
        bounds=QRectF(self.rect()).adjusted(1,1,-1,-1)
        rounded(p,bounds,self.c["card"],self.c["track"])
        size=(self.width()-12)/len(self.buttons)
        extra=abs(math.sin(self.position*math.pi))*size*.095
        rect=QRectF(6+self.position*size-extra,6,size+2*extra,44)
        rounded(p,rect,self.c["tint"],self.c["end"])

