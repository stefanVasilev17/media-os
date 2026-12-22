"""Fail-closed, loopback-only network guard for trusted image builds.
The same immutable Syd policy is used for the test and the build command.
No production credentials, model source, or candidate render is authorized here.
"""
import errno
import fcntl
import ipaddress
import struct
import os
import socket
import subprocess
import sys

def policy(syd):
    return [syd, "-poff", "-mtrace/allow_unsafe_exec_memory:true",
            "-mtrace/allow_unsafe_exec_libc:true",
            "-msandbox/net:on",
            "-mallow/net/bind+127.0.0.1/8!0-65535",
            "-mallow/net/connect+127.0.0.1/8!0-65535",
            "-mallow/net/bind+::1/128!0-65535",
            "-mallow/net/connect+::1/128!0-65535",
            "-mallow/net/bind+/run/postgresql/***",
            "-mallow/net/connect+/run/postgresql/***",
            "-mallow/net/bind+/var/run/postgresql/***",
            "-mallow/net/connect+/var/run/postgresql/***",
            "-mlock:on", "--"]

def direct_tcp(host, port):
    with socket.create_connection((host, port), timeout=1):
        pass

def child(host, local_port, blocked_port, udp_port):
    # Positive control: the allowed address must be reachable.
    direct_tcp("127.0.0.1", local_port)
    # Negative control: parent has a real, reachable listener at this address.
    try:
        direct_tcp(host, blocked_port)
    except OSError as exc:
        if exc.errno not in (errno.EACCES, errno.EPERM, errno.ECONNREFUSED):
            raise
    else:
        raise RuntimeError("non-loopback TCP was allowed")
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as udp:
        try:
            udp.sendto(b"MEDIAOS_SYNTHETIC_PROBE", (host, udp_port))
        except OSError:
            pass
        else:
            raise RuntimeError("non-loopback UDP send was allowed")
    print("MEDIAOS_BUILD_NETWORK_PROBE_PASS", flush=True)

def main():
    syd, *command = sys.argv[1:]
    if not command:
        raise RuntimeError("missing build command")
    host = None
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as discovery:
        for line in open("/proc/net/dev", encoding="ascii"):
            if ":" not in line:
                continue
            name = line.split(":", 1)[0].strip()
            try:
                result = fcntl.ioctl(discovery, 0x8915, struct.pack("256s", name.encode()))
            except OSError:
                continue
            address = socket.inet_ntoa(result[20:24])
            if not ipaddress.ip_address(address).is_loopback and address != "0.0.0.0":
                host = address
                break
    if host is None:
        raise RuntimeError("no non-loopback interface for positive control")
    with socket.socket() as local, socket.socket() as external, \
            socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as udp:
        for sock, addr in ((local, "127.0.0.1"), (external, host)):
            sock.bind((addr, 0))
            sock.listen(4)
        udp.bind((host, 0))
        lp, ep, up = (s.getsockname()[1] for s in (local, external, udp))
        # Confirm negative target would be reachable without the policy.
        direct_tcp(host, ep)
        with external.accept()[0]:
            pass
        result = subprocess.run(
            policy(syd) + [sys.executable, __file__, "--child", host,
                           str(lp), str(ep), str(up)],
            capture_output=True, text=True, timeout=25, close_fds=True)
        if result.returncode or result.stdout.strip() != "MEDIAOS_BUILD_NETWORK_PROBE_PASS":
            print(result.stderr, file=sys.stderr)
            raise RuntimeError("Syd network guard preflight failed")
        external.settimeout(0.1)
        udp.settimeout(0.1)
        try:
            with external.accept()[0]:
                raise RuntimeError("non-loopback TCP reached receiver")
        except TimeoutError:
            pass
        try:
            udp.recvfrom(1024)
            raise RuntimeError("non-loopback UDP reached receiver")
        except TimeoutError:
            pass
    print("MEDIAOS_BUILD_NETWORK_PROBE_PASS", flush=True)
    os.execv(syd, policy(syd) + command)

if __name__ == "__main__":
    if len(sys.argv) == 6 and sys.argv[1] == "--child":
        child(sys.argv[2], *map(int, sys.argv[3:]))
    else:
        main()
