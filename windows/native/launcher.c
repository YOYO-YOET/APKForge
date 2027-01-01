/* APK Forge — Windows x64 GUI bootstrap. Paths are absolute UTF-16, no shell. */
#define WIN32_LEAN_AND_MEAN
#ifndef _WIN32_WINNT
#define _WIN32_WINNT 0x0A00
#endif
#include <windows.h>
#include <shellapi.h>
#include <wchar.h>

#define CAP 32768
static wchar_t root[CAP], runtime[CAP], library[CAP], program[CAP], script[CAP], plugins[CAP];
typedef int (__cdecl *PythonMain)(int argc, wchar_t **argv);

static int fail(const wchar_t *text) {
    wchar_t message[1024];
    _snwprintf(message,1023,L"%ls\n\nPlease extract the complete folder before starting APK Forge.\n请先完整解压软件文件夹。\n\nWindows: %lu",text,(unsigned long)GetLastError());
    message[1023]=L'\0';
    MessageBoxW(NULL,message,L"APK Forge 0.9.3",MB_OK|MB_ICONERROR);
    return 1;
}
static void join(wchar_t *dest,const wchar_t *part) {
    wcscpy(dest,root);
    wcscat(dest,part);
}
int WINAPI wWinMain(HINSTANCE instance,HINSTANCE previous,LPWSTR raw,int show) {
    DWORD length=GetModuleFileNameW(NULL,root,CAP);
    if(!length || length>=CAP-100) return fail(L"The application folder path is too long.");
    wchar_t *base=wcsrchr(root,L'\\');
    if(!base) return fail(L"Cannot locate the application folder.");
    base[1]=0;
    join(runtime,L"runtime");
    join(library,L"runtime\\python313.dll");
    join(program,L"runtime\\pythonw.exe");
    join(script,L"desktop.py");
    join(plugins,L"runtime\\PySide6\\plugins");
    if(GetFileAttributesW(script)==INVALID_FILE_ATTRIBUTES ||
       GetFileAttributesW(plugins)==INVALID_FILE_ATTRIBUTES)
        return fail(L"Application files are missing.");
    if(!SetDefaultDllDirectories(LOAD_LIBRARY_SEARCH_DEFAULT_DIRS) || !AddDllDirectory(runtime))
        return fail(L"Cannot configure the DLL search path.");
    SetEnvironmentVariableW(L"QT_PLUGIN_PATH",plugins);
    SetEnvironmentVariableW(L"QT_QPA_PLATFORM_PLUGIN_PATH",NULL);
    SetEnvironmentVariableW(L"QT_QPA_PLATFORM",L"windows");
    HMODULE python=LoadLibraryExW(library,NULL,LOAD_LIBRARY_SEARCH_DLL_LOAD_DIR|LOAD_LIBRARY_SEARCH_DEFAULT_DIRS);
    if(!python) return fail(L"Cannot load runtime\\python313.dll.");
    PythonMain run=(PythonMain)GetProcAddress(python,"Py_Main");
    if(!run) return fail(L"Embedded runtime is invalid.");
    int count=0;
    wchar_t **args=CommandLineToArgvW(GetCommandLineW(),&count);
    if(!args || count<1) return fail(L"Cannot parse command line.");
    wchar_t **argv=(wchar_t **)LocalAlloc(LPTR,sizeof(wchar_t *)*(count+4));
    if(!argv) return fail(L"Not enough memory.");
    argv[0]=program;
    argv[1]=L"-B";
    argv[2]=script;
    for(int i=1;i<count;i++) argv[i+2]=args[i];
    int status=run(count+2,argv);
    LocalFree(argv);
    LocalFree(args);
    return status;
}
