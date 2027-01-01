"""Exercise the Qt window against generated trusted fixtures. Works with QT_QPA_PLATFORM=offscreen."""
from pathlib import Path
import os
import sys
import time
from PySide6.QtCore import QMimeData, QPoint, QPointF, Qt, QUrl, QTimer
from PySide6.QtGui import QDragEnterEvent, QDropEvent
from PySide6.QtWidgets import QApplication, QPushButton, QCheckBox, QDialog
from PySide6.QtTest import QTest

from forge.desktop import Window, Store


def wait_until(test, seconds=120):
    deadline=time.time()+seconds
    while not test():
        QApplication.processEvents()
        if time.time()>deadline:
            raise TimeoutError("Qt event condition timed out")
        QTest.qWait(40)
    QTest.qWait(100)


def click(button):
    assert button.isEnabled() and button.isVisible(),button.text()
    QTest.mouseClick(button, Qt.LeftButton)
    QTest.qWait(30)


def main(inputs, output, build):
    output.mkdir(parents=True,exist_ok=True)
    app=QApplication([])
    app.setStyle("Fusion")
    errors=[]
    sys.excepthook=lambda typ,value,tb:errors.append((typ,value))
    window=Window(Store())
    window.english=False
    window.appearance="light"
    window.render()
    window.show()
    QTest.qWait(180)
    window.grab().save(str(output/"projects.png"))
    if not window.offline.isChecked():
        click(window.offline)
    assert window.offline.isChecked() and not window.install.isEnabled()
    mime=QMimeData()
    paths=[inputs/"java873.zip",inputs/"nested873.zip"]
    mime.setUrls([QUrl.fromLocalFile(str(p)) for p in paths])
    event=QDragEnterEvent(QPoint(90,90),Qt.CopyAction,mime,Qt.LeftButton,Qt.NoModifier)
    QApplication.sendEvent(window,event)
    assert event.isAccepted()
    event=QDropEvent(QPointF(90,90),Qt.CopyAction,mime,Qt.LeftButton,Qt.NoModifier)
    QApplication.sendEvent(window,event)
    assert len(window.projects)==2 and len(window.selection())==2
    wait_until(lambda:window.queue.current is None,180)
    assert all(r.result["state"]=="ready" for r in window.projects),[r.result.get("lines",[])[-3:] for r in window.projects]
    assert window.buildBtn.isEnabled()
    assert len(window.selection())==2
    window.grab().save(str(output/"selected.png"))
    print("PASS drag/drop, queued preflight, offline and selection",flush=True)
    click(window.rail.buttons[1])
    QTest.qWait(350)
    assert window.stack.currentIndex()==1
    window.grab().save(str(output/"jobs.png"))
    click(window.rail.buttons[2])
    wait_until(lambda:window.queue.current is None)
    window.grab().save(str(output/"environment.png"))
    click(window.rail.buttons[3])
    assert len(window.history)>=2
    window.grab().save(str(output/"history.png"))
    click(window.rail.buttons[0])
    window.appearance="dark"
    window.language()
    QTest.qWait(180)
    assert window.dark and window.english and len(window.selection())==2
    window.grab().save(str(output/"dark.png"))
    window.resize(930,680)
    QTest.qWait(150)
    window.grab().save(str(output/"compact.png"))
    window.resize(1160,790)
    print("PASS navigation, tools, history, light/dark, English/Chinese",flush=True)
    if build:
        def trust():
            dialog=app.activeModalWidget()
            assert isinstance(dialog,QDialog)
            box=dialog.findChild(QCheckBox)
            assert not box.isChecked()
            box.setChecked(True)
            next(b for b in dialog.findChildren(QPushButton) if b.objectName()=="primary").click()
        QTimer.singleShot(140,trust)
        click(window.buildBtn)
        wait_until(lambda:window.queue.current is not None)
        assert window.stack.currentIndex()==1
        wait_until(lambda:window.log.toPlainText().strip()!="")
        window.grab().save(str(output/"live.png"))
        wait_until(lambda:window.queue.current is None,1100)
        results=[v.result for v in window.requests if v.kind=="build"]
        assert len(results)==2 and all(d["state"]=="success" and d["artifacts"][0]["signed"] for d in results),[r.get("lines",[])[-4:] for r in results]
        window.grab().save(str(output/"signed.png"))
        print("PASS confirmed trust, two real builds through the GUI, live logs and signature verification",flush=True)
    assert not errors,errors
    window.close()
    app.processEvents()


if __name__=="__main__":
    main(Path(sys.argv[1]),Path(sys.argv[2]),"--build" in sys.argv)

