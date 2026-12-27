// Watch stdin so Android process death and cancellation stop the entire build group.
#include <unistd.h>
#include <signal.h>
#include <stdlib.h>
#include <stdio.h>
#include <poll.h>
#include <errno.h>
#include <sys/wait.h>
#include <fcntl.h>

int main(int argc, char **argv) {
    if (argc < 2) return 125;
    pid_t child = fork();
    if (child < 0) { perror("fork"); return 125; }
    if (!child) {
        if (setpgid(0,0)) { perror("setpgid"); _exit(125); }
        int fd = open("/dev/null",O_RDONLY);
        if (fd < 0 || dup2(fd,0)<0) _exit(125);
        if (fd > 0) close(fd);
        execv(argv[1],argv+1);
        perror("execv"); _exit(126);
    }
    setpgid(child,child);
    struct pollfd p = { .fd=0, .events=POLLIN };
    int status=0;
    for (;;) {
        pid_t w = waitpid(child,&status,WNOHANG);
        if (w==child) break;
        if (w<0 && errno!=EINTR) return 125;
        int n=poll(&p,1,180);
        if (n>0 || (n<0 && errno!=EINTR)) {
            kill(-child,SIGKILL); kill(child,SIGKILL);
            while (waitpid(child,&status,0)<0 && errno==EINTR) {}
            return 130;
        }
    }
    kill(-child,SIGKILL);
    return WIFEXITED(status)?WEXITSTATUS(status):128+WTERMSIG(status);
}
