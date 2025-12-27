# Linux Networking Deep Dive - DevOps Edition

A practical guide to understanding network traffic flow, debugging, and tracing in Linux systems.

---

## Table of Contents

1. [The Big Picture](#the-big-picture)
2. [Network Layers (OSI/TCP-IP)](#network-layers)
3. [IP Addresses](#ip-addresses)
4. [Network Interfaces](#network-interfaces)
5. [Ports](#ports)
6. [Netfilter & iptables](#netfilter--iptables)
7. [Network Namespaces (Docker/K8s)](#network-namespaces)
8. [Proxies](#proxies)
9. [Traffic Flow Scenarios](#traffic-flow-scenarios)
10. [Debugging Tools](#debugging-tools)
11. [Practical Labs](#practical-labs)

---

## The Big Picture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           NETWORK TRAFFIC FLOW                               │
│                                                                             │
│   INTERNET                                                                  │
│      │                                                                      │
│      ▼                                                                      │
│   [Router/Gateway] ─── Public IP (e.g., 203.0.113.50)                      │
│      │                                                                      │
│      │ NAT (Network Address Translation)                                    │
│      ▼                                                                      │
│   [Firewall] ─── iptables/nftables/ufw                                     │
│      │                                                                      │
│      ▼                                                                      │
│   [Network Interface] ─── eth0 (192.168.11.67)                             │
│      │                                                                      │
│      ▼                                                                      │
│   [Netfilter] ─── Kernel packet filtering                                  │
│      │                                                                      │
│      ├──► [Docker Network] ─── docker0 (172.17.0.1)                        │
│      │         │                                                            │
│      │         └──► [Container] ─── veth (172.17.0.2)                      │
│      │                                                                      │
│      └──► [Application] ─── Bound to port (e.g., :8080)                    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Network Layers

### OSI Model vs TCP/IP Model

```
┌─────────────────────────────────────────────────────────────────┐
│         OSI MODEL              │        TCP/IP MODEL            │
├────────────────────────────────┼────────────────────────────────┤
│  7. Application  (HTTP, SSH)   │                                │
│  6. Presentation (SSL/TLS)     │  4. Application (HTTP, SSH)    │
│  5. Session      (Sockets)     │                                │
├────────────────────────────────┼────────────────────────────────┤
│  4. Transport    (TCP, UDP)    │  3. Transport (TCP, UDP)       │
├────────────────────────────────┼────────────────────────────────┤
│  3. Network      (IP, ICMP)    │  2. Internet (IP, ICMP)        │
├────────────────────────────────┼────────────────────────────────┤
│  2. Data Link    (Ethernet)    │  1. Network Access             │
│  1. Physical     (Cables)      │     (Ethernet, WiFi)           │
└────────────────────────────────┴────────────────────────────────┘
```

### What Happens at Each Layer

```
Application wants to send "Hello" to google.com:443

Layer 7 (Application):  "Hello" + HTTP headers
                            ▼
Layer 4 (Transport):    [TCP Header: src_port=54321, dst_port=443] + data
                            ▼
Layer 3 (Network):      [IP Header: src=192.168.11.67, dst=142.250.x.x] + TCP + data
                            ▼
Layer 2 (Data Link):    [Ethernet: src_mac, dst_mac] + IP + TCP + data
                            ▼
Layer 1 (Physical):     Electrical signals on wire / Radio waves
```

---

## IP Addresses

### Address Types

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                           IP ADDRESS TYPES                                   │
├─────────────────┬───────────────────────────────────────────────────────────┤
│  127.0.0.1      │  LOOPBACK - localhost, never leaves the machine           │
│  (lo interface) │  Used for: local services, testing, inter-process comm    │
├─────────────────┼───────────────────────────────────────────────────────────┤
│  10.x.x.x       │  PRIVATE (Class A) - 16 million addresses                 │
│  172.16-31.x.x  │  PRIVATE (Class B) - 1 million addresses                  │
│  192.168.x.x    │  PRIVATE (Class C) - 65,536 addresses                     │
│                 │  Used for: LANs, home networks, corporate networks        │
│                 │  NOT routable on internet (needs NAT)                     │
├─────────────────┼───────────────────────────────────────────────────────────┤
│  Public IPs     │  ROUTABLE - assigned by ISP, globally unique              │
│  (e.g., 8.8.8.8)│  Used for: Internet-facing servers, external services     │
├─────────────────┼───────────────────────────────────────────────────────────┤
│  169.254.x.x    │  LINK-LOCAL - auto-assigned when DHCP fails               │
│                 │  Used for: APIPA, device-to-device without DHCP           │
├─────────────────┼───────────────────────────────────────────────────────────┤
│  0.0.0.0        │  ALL INTERFACES - bind to every available interface       │
│                 │  Used for: Servers that accept connections from anywhere  │
├─────────────────┼───────────────────────────────────────────────────────────┤
│  255.255.255.255│  BROADCAST - send to all hosts on local network           │
│                 │  Used for: DHCP discovery, ARP                            │
└─────────────────┴───────────────────────────────────────────────────────────┘
```

### Special Docker/K8s Networks

```
┌─────────────────┬───────────────────────────────────────────────────────────┐
│  172.17.0.0/16  │  Docker default bridge network                            │
│  10.244.0.0/16  │  Kubernetes pod network (Flannel default)                 │
│  10.96.0.0/12   │  Kubernetes service network (ClusterIP)                   │
└─────────────────┴───────────────────────────────────────────────────────────┘
```

### Subnet Masks & CIDR

```
CIDR Notation: 192.168.11.0/24

/24 means: 24 bits for network, 8 bits for hosts
           255.255.255.0 subnet mask
           256 total addresses (254 usable)

Common CIDR blocks:
┌────────┬─────────────────┬──────────────┬─────────────┐
│ CIDR   │ Subnet Mask     │ Total IPs    │ Usable IPs  │
├────────┼─────────────────┼──────────────┼─────────────┤
│ /32    │ 255.255.255.255 │ 1            │ 1 (single)  │
│ /24    │ 255.255.255.0   │ 256          │ 254         │
│ /16    │ 255.255.0.0     │ 65,536       │ 65,534      │
│ /8     │ 255.0.0.0       │ 16,777,216   │ 16,777,214  │
└────────┴─────────────────┴──────────────┴─────────────┘
```

---

## Network Interfaces

### Interface Types

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         NETWORK INTERFACES                                   │
├─────────────┬───────────────────────────────────────────────────────────────┤
│  lo         │  Loopback - 127.0.0.1, internal communication                 │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  eth0/ens*  │  Physical Ethernet - your main network connection             │
│  enp0s3     │  Predictable naming (en=ethernet, p0=bus, s3=slot)            │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  wlan0      │  Wireless interface                                           │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  docker0    │  Docker bridge - connects containers to host                  │
│             │  Default: 172.17.0.1                                          │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  veth*      │  Virtual Ethernet - one end in container, one on host         │
│             │  Created for each container                                   │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  br-*       │  Bridge - Docker custom networks                              │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  cni0       │  Container Network Interface - Kubernetes pod networking      │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  flannel.1  │  Flannel overlay - K8s cross-node pod communication           │
├─────────────┼───────────────────────────────────────────────────────────────┤
│  tun0/tap0  │  Virtual tunnel - VPNs (OpenVPN, WireGuard)                   │
└─────────────┴───────────────────────────────────────────────────────────────┘
```

### Commands to Explore Interfaces

```bash
# List all interfaces
ip link show
ip addr show

# Detailed interface info
ip -s link show eth0    # Stats (packets, errors)
ethtool eth0            # Hardware details

# Routing table
ip route show
route -n

# ARP cache (IP to MAC mappings)
ip neigh show
arp -n
```

---

## Ports

### Port Ranges

```
┌─────────────────┬─────────────────────────────────────────────────────────────┐
│  0 - 1023       │  WELL-KNOWN (Privileged) - requires root                    │
│                 │  22=SSH, 80=HTTP, 443=HTTPS, 53=DNS                         │
├─────────────────┼─────────────────────────────────────────────────────────────┤
│  1024 - 49151   │  REGISTERED - assigned by IANA for specific services       │
│                 │  3306=MySQL, 5432=PostgreSQL, 6379=Redis, 8080=HTTP-alt     │
├─────────────────┼─────────────────────────────────────────────────────────────┤
│  49152 - 65535  │  EPHEMERAL (Dynamic) - client-side source ports             │
│                 │  Assigned temporarily for outgoing connections              │
└─────────────────┴─────────────────────────────────────────────────────────────┘
```

### Port States

```
┌─────────────────┬─────────────────────────────────────────────────────────────┐
│  LISTEN         │  Waiting for incoming connections (server)                  │
│  ESTABLISHED    │  Active connection between client and server                │
│  TIME_WAIT      │  Connection closed, waiting before reuse (2*MSL ~60s)       │
│  CLOSE_WAIT     │  Remote closed, waiting for local app to close              │
│  SYN_SENT       │  Client sent SYN, waiting for SYN-ACK                       │
│  SYN_RECV       │  Server received SYN, sent SYN-ACK, waiting for ACK         │
└─────────────────┴─────────────────────────────────────────────────────────────┘
```

### TCP Connection Lifecycle

```
CLIENT                                    SERVER
   │                                         │
   │  ──────── SYN (seq=100) ───────────►   │  SYN_SENT → SYN_RECV
   │                                         │
   │  ◄─── SYN-ACK (seq=300, ack=101) ────  │
   │                                         │
   │  ──────── ACK (ack=301) ───────────►   │  ESTABLISHED
   │                                         │
   │  ◄──────── DATA ──────────►            │  (communication)
   │                                         │
   │  ──────── FIN ─────────────────────►   │  FIN_WAIT_1
   │  ◄─────── ACK ─────────────────────    │  CLOSE_WAIT
   │  ◄─────── FIN ─────────────────────    │  LAST_ACK
   │  ──────── ACK ─────────────────────►   │  TIME_WAIT → CLOSED
```

---

## Netfilter & iptables

### The Netfilter Framework

```
Netfilter is the kernel framework. iptables is the CLI tool to configure it.
nftables is the modern replacement (but iptables still widely used).

┌─────────────────────────────────────────────────────────────────────────────┐
│                        NETFILTER PACKET FLOW                                 │
│                                                                             │
│                          ┌─────────────┐                                    │
│    INCOMING PACKET ────► │ PREROUTING  │                                    │
│                          └──────┬──────┘                                    │
│                                 │                                           │
│                    ┌────────────┴────────────┐                              │
│                    │    Routing Decision     │                              │
│                    └────────────┬────────────┘                              │
│                    ▼                         ▼                              │
│           ┌───────────────┐         ┌───────────────┐                       │
│           │    FORWARD    │         │     INPUT     │                       │
│           │ (not for me)  │         │  (for me)     │                       │
│           └───────┬───────┘         └───────┬───────┘                       │
│                   │                         │                               │
│                   │                         ▼                               │
│                   │                 ┌───────────────┐                       │
│                   │                 │  Local Process │                      │
│                   │                 └───────┬───────┘                       │
│                   │                         │                               │
│                   │                         ▼                               │
│                   │                 ┌───────────────┐                       │
│                   │                 │    OUTPUT     │                       │
│                   │                 └───────┬───────┘                       │
│                   │                         │                               │
│                   └────────────┬────────────┘                               │
│                                ▼                                            │
│                       ┌───────────────┐                                     │
│                       │  POSTROUTING  │                                     │
│                       └───────┬───────┘                                     │
│                               ▼                                             │
│                        OUTGOING PACKET                                      │
└─────────────────────────────────────────────────────────────────────────────┘
```

### iptables Tables

```
┌─────────────┬────────────────────────────────────────────────────────────────┐
│  TABLE      │  PURPOSE                                                       │
├─────────────┼────────────────────────────────────────────────────────────────┤
│  filter     │  DEFAULT - Accept, drop, or reject packets                     │
│             │  Chains: INPUT, FORWARD, OUTPUT                                │
├─────────────┼────────────────────────────────────────────────────────────────┤
│  nat        │  Network Address Translation - modify source/dest addresses   │
│             │  Chains: PREROUTING, OUTPUT, POSTROUTING                       │
│             │  Used for: Port forwarding, masquerading, Docker networking    │
├─────────────┼────────────────────────────────────────────────────────────────┤
│  mangle     │  Packet alteration - modify TTL, TOS, mark packets             │
│             │  Chains: All five                                              │
├─────────────┼────────────────────────────────────────────────────────────────┤
│  raw        │  Connection tracking exemptions - before conntrack             │
│             │  Chains: PREROUTING, OUTPUT                                    │
└─────────────┴────────────────────────────────────────────────────────────────┘
```

### iptables Rules Examples

```bash
# View all rules
sudo iptables -L -n -v              # filter table
sudo iptables -t nat -L -n -v       # nat table

# Common rule patterns
# -A = append, -I = insert at position, -D = delete
# -s = source, -d = dest, -p = protocol
# --dport = dest port, --sport = source port
# -j = jump to target (ACCEPT, DROP, REJECT, DNAT, SNAT, MASQUERADE)

# Block incoming from IP
sudo iptables -A INPUT -s 192.168.1.100 -j DROP

# Allow incoming SSH
sudo iptables -A INPUT -p tcp --dport 22 -j ACCEPT

# Port forwarding (DNAT) - external:8080 → internal:80
sudo iptables -t nat -A PREROUTING -p tcp --dport 8080 -j DNAT --to-destination 192.168.1.10:80

# Masquerade outgoing traffic (NAT for outbound)
sudo iptables -t nat -A POSTROUTING -o eth0 -j MASQUERADE

# Log dropped packets
sudo iptables -A INPUT -j LOG --log-prefix "DROPPED: " --log-level 4
```

### How Docker Uses iptables

```bash
# Docker creates these chains:
# DOCKER - container port rules
# DOCKER-ISOLATION - isolate networks
# DOCKER-USER - user-defined rules (processed first)

# See Docker's NAT rules
sudo iptables -t nat -L -n | grep -A 20 DOCKER

# When you run: docker run -p 8081:8080 myapp
# Docker adds:
# -A DOCKER -p tcp --dport 8081 -j DNAT --to-destination 172.17.0.2:8080
```

---

## Network Namespaces

### What Are Namespaces?

```
Network namespaces provide isolated network stacks.
Each namespace has its own:
- Interfaces
- IP addresses
- Routing tables
- iptables rules
- Ports

Docker containers and K8s pods each have their own network namespace.
```

### Namespace Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              HOST                                           │
│  ┌──────────────────────────────────────────────────────────────────────┐  │
│  │  Root Network Namespace (default)                                     │  │
│  │  - eth0 (192.168.11.67)                                              │  │
│  │  - docker0 (172.17.0.1)                                              │  │
│  │  - lo (127.0.0.1)                                                    │  │
│  │  - veth123abc ◄──────────────────┐                                   │  │
│  │  - veth456def ◄────────────────┐ │                                   │  │
│  └────────────────────────────────┼─┼───────────────────────────────────┘  │
│                                   │ │                                       │
│  ┌────────────────────────────┐   │ │   ┌────────────────────────────┐     │
│  │  Container A Namespace     │   │ │   │  Container B Namespace     │     │
│  │  - eth0 (172.17.0.2) ──────┼───┘ │   │  - eth0 (172.17.0.3) ──────┼─────┘
│  │  - lo (127.0.0.1)          │     │   │  - lo (127.0.0.1)          │
│  └────────────────────────────┘     │   └────────────────────────────┘
│                                     │                                       │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Commands to Explore Namespaces

```bash
# List network namespaces
sudo ip netns list

# Docker containers use namespaces (find PID first)
docker inspect <container_id> --format '{{.State.Pid}}'

# Enter container's namespace
sudo nsenter -t <PID> -n ip addr
sudo nsenter -t <PID> -n ss -tlnp

# Or via Docker
docker exec <container_id> ip addr
docker exec <container_id> ss -tlnp
```

---

## Proxies

### Proxy Types

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                            FORWARD PROXY                                     │
│                                                                             │
│   CLIENT ────► PROXY ────► INTERNET ────► SERVER                            │
│                                                                             │
│   - Client knows about proxy (configured in browser/app)                    │
│   - Proxy makes requests on behalf of client                                │
│   - Use cases: Caching, filtering, anonymity, bypass restrictions           │
│   - Examples: Squid, corporate proxies                                      │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│                            REVERSE PROXY                                     │
│                                                                             │
│   CLIENT ────► PROXY ────► SERVER(s)                                        │
│                                                                             │
│   - Client doesn't know about backend servers                               │
│   - Proxy receives requests and forwards to backends                        │
│   - Use cases: Load balancing, SSL termination, caching, security           │
│   - Examples: Nginx, HAProxy, Traefik, Envoy                                │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│                         TRANSPARENT PROXY                                    │
│                                                                             │
│   CLIENT ────► [PROXY] ────► SERVER                                         │
│                  ▲                                                          │
│            (invisible)                                                      │
│                                                                             │
│   - Client doesn't configure anything                                       │
│   - Network routes traffic through proxy automatically                      │
│   - Use cases: ISP caching, corporate monitoring                            │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Kubernetes Proxy Components

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      KUBERNETES NETWORKING                                   │
│                                                                             │
│   EXTERNAL                                                                  │
│      │                                                                      │
│      ▼                                                                      │
│   ┌─────────────┐                                                           │
│   │   Ingress   │  L7 proxy (HTTP routing by host/path)                    │
│   │  Controller │  Examples: Nginx Ingress, Traefik                        │
│   └──────┬──────┘                                                           │
│          │                                                                  │
│          ▼                                                                  │
│   ┌─────────────┐                                                           │
│   │   Service   │  L4 load balancer (ClusterIP, NodePort, LoadBalancer)    │
│   │  (kube-proxy)│  iptables/IPVS rules                                     │
│   └──────┬──────┘                                                           │
│          │                                                                  │
│          ▼                                                                  │
│   ┌─────────────┐                                                           │
│   │    Pods     │  Actual application containers                           │
│   └─────────────┘                                                           │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Traffic Flow Scenarios

### Scenario 1: Local Process to Local Process

```
App A (port 3000) → App B (port 8080) via localhost

┌─────────────────────────────────────────────────────────────────────────────┐
│  1. App A: connect(127.0.0.1:8080)                                          │
│  2. Kernel: Check routing table → loopback interface                        │
│  3. Packet enters lo interface                                              │
│  4. Netfilter: OUTPUT chain (filter table)                                  │
│  5. Netfilter: INPUT chain (filter table)                                   │
│  6. Kernel: Deliver to socket bound to :8080                                │
│  7. App B: receives connection                                              │
│                                                                             │
│  Note: Packet never leaves the machine, no physical network involved        │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Scenario 2: External Client to Docker Container

```
External (curl 192.168.11.67:8081) → Container (172.17.0.2:8080)

┌─────────────────────────────────────────────────────────────────────────────┐
│  1. Packet arrives at eth0 (192.168.11.67:8081)                             │
│  2. Netfilter PREROUTING (nat table):                                       │
│     - DNAT rule: --dport 8081 → 172.17.0.2:8080                            │
│     - Destination IP changed: 192.168.11.67 → 172.17.0.2                   │
│  3. Routing decision: dest 172.17.0.0/16 → docker0 interface               │
│  4. Netfilter FORWARD chain (filter table): ACCEPT                          │
│  5. Packet sent to docker0 bridge                                           │
│  6. Bridge forwards to veth pair                                            │
│  7. Packet enters container namespace via eth0                              │
│  8. Container app receives on :8080                                         │
│                                                                             │
│  Response path reverses: SNAT changes source back to host IP                │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Scenario 3: Container to Internet

```
Container (172.17.0.2) → curl google.com (142.250.x.x)

┌─────────────────────────────────────────────────────────────────────────────┐
│  1. Container: DNS lookup google.com (via host's DNS)                       │
│  2. Container: connect(142.250.x.x:443)                                     │
│  3. Packet leaves container eth0 (src: 172.17.0.2)                          │
│  4. Packet crosses veth pair to docker0 bridge                              │
│  5. Routing: dest not local → forward to default gateway via eth0           │
│  6. Netfilter POSTROUTING (nat table):                                      │
│     - MASQUERADE: src 172.17.0.2 → 192.168.11.67 (host IP)                 │
│  7. Packet leaves eth0 to router                                            │
│  8. Router: NAT to public IP, forward to internet                           │
│  9. Google responds to public IP                                            │
│ 10. Router: NAT back to 192.168.11.67                                       │
│ 11. Host: conntrack matches, reverse NAT to 172.17.0.2                      │
│ 12. Packet delivered to container                                           │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Scenario 4: Pod to Pod (Same Node) in Kubernetes

```
Pod A (10.244.0.5) → Pod B (10.244.0.10) on same node

┌─────────────────────────────────────────────────────────────────────────────┐
│  1. Pod A: connect(10.244.0.10:8080)                                        │
│  2. Packet leaves Pod A's eth0                                              │
│  3. Crosses veth pair to cni0 bridge                                        │
│  4. Bridge sees dest MAC, forwards to Pod B's veth                          │
│  5. Packet enters Pod B namespace                                           │
│  6. Pod B receives on :8080                                                 │
│                                                                             │
│  Note: Stays within the node, uses bridge networking                        │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Scenario 5: Pod to Service (ClusterIP)

```
Pod A → Service (10.96.0.100:80) → Pod B (10.244.0.10:8080)

┌─────────────────────────────────────────────────────────────────────────────┐
│  1. Pod A: connect(10.96.0.100:80)  # Service ClusterIP                     │
│  2. Packet leaves Pod A namespace                                           │
│  3. kube-proxy iptables rules kick in:                                      │
│     - DNAT: 10.96.0.100:80 → 10.244.0.10:8080 (actual pod)                 │
│     - Load balancing: random/round-robin if multiple pods                   │
│  4. Routing delivers to Pod B                                               │
│  5. Pod B responds, reverse NAT back to Pod A                               │
│                                                                             │
│  Note: ClusterIP is virtual, only exists in iptables rules                  │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Debugging Tools

### Layer by Layer Tools

```
┌──────────────┬────────────────────────────────────────────────────────────────┐
│  LAYER       │  TOOLS                                                         │
├──────────────┼────────────────────────────────────────────────────────────────┤
│  Application │  curl, wget, httpie, telnet, nc (netcat), openssl s_client     │
├──────────────┼────────────────────────────────────────────────────────────────┤
│  Transport   │  ss, netstat, lsof, tcpdump (TCP/UDP level)                    │
├──────────────┼────────────────────────────────────────────────────────────────┤
│  Network     │  ping, traceroute, mtr, ip route, tcpdump (IP level)           │
├──────────────┼────────────────────────────────────────────────────────────────┤
│  Data Link   │  ip link, ethtool, arp, tcpdump (Ethernet level)               │
├──────────────┼────────────────────────────────────────────────────────────────┤
│  Firewall    │  iptables -L, iptables -t nat -L, nft list ruleset             │
└──────────────┴────────────────────────────────────────────────────────────────┘
```

### Essential Commands

```bash
# ═══════════════════════════════════════════════════════════════════════════
# CONNECTIVITY TESTS
# ═══════════════════════════════════════════════════════════════════════════

# Basic connectivity
ping 8.8.8.8                      # ICMP echo (is host reachable?)
ping -c 4 google.com              # With DNS resolution

# TCP connectivity test
nc -zv 192.168.11.67 8080         # Is port open? (-z = scan, -v = verbose)
telnet 192.168.11.67 8080         # Interactive TCP connection

# HTTP test
curl -v http://localhost:8080/    # Verbose HTTP request
curl -I http://localhost:8080/    # Headers only

# ═══════════════════════════════════════════════════════════════════════════
# PATH TRACING
# ═══════════════════════════════════════════════════════════════════════════

# Trace route to destination (shows each hop)
traceroute google.com             # Uses UDP by default
traceroute -T google.com          # Use TCP (better for firewalled networks)
traceroute -I google.com          # Use ICMP

# Better traceroute (continuous)
mtr google.com                    # Real-time path analysis

# ═══════════════════════════════════════════════════════════════════════════
# PORT & SOCKET INSPECTION
# ═══════════════════════════════════════════════════════════════════════════

# List listening ports
ss -tlnp                          # TCP listening with process
ss -ulnp                          # UDP listening with process
ss -anp                           # All connections with process

# Filter by port
ss -tlnp | grep :8080
ss -tlnp 'sport = :8080'          # ss filter syntax

# List established connections
ss -tnp state established

# Find what's using a port
sudo lsof -i :8080                # Process using port 8080
sudo fuser 8080/tcp               # PID using port 8080

# ═══════════════════════════════════════════════════════════════════════════
# INTERFACE & ROUTING
# ═══════════════════════════════════════════════════════════════════════════

# Interface info
ip addr show                      # All interfaces and IPs
ip link show                      # Interface status (up/down)
ip -s link show eth0              # Interface statistics

# Routing
ip route show                     # Routing table
ip route get 8.8.8.8              # Which route for this destination?

# ARP (IP to MAC)
ip neigh show                     # ARP cache
arp -n                            # Alternative

# ═══════════════════════════════════════════════════════════════════════════
# PACKET CAPTURE (tcpdump)
# ═══════════════════════════════════════════════════════════════════════════

# Capture all traffic on interface
sudo tcpdump -i eth0

# Filter by host
sudo tcpdump -i eth0 host 192.168.11.100

# Filter by port
sudo tcpdump -i eth0 port 8080
sudo tcpdump -i any port 8080     # All interfaces

# Filter by protocol
sudo tcpdump -i eth0 tcp
sudo tcpdump -i eth0 icmp

# Detailed output
sudo tcpdump -i eth0 -nn -vv port 8080
# -nn = don't resolve names, -vv = very verbose

# Capture to file (for Wireshark)
sudo tcpdump -i eth0 -w capture.pcap port 8080

# Common filters
sudo tcpdump -i any 'tcp port 8080 and host 172.17.0.2'
sudo tcpdump -i docker0 'tcp[tcpflags] & tcp-syn != 0'  # SYN packets only

# ═══════════════════════════════════════════════════════════════════════════
# DNS
# ═══════════════════════════════════════════════════════════════════════════

# DNS lookup
dig google.com                    # Detailed DNS query
dig +short google.com             # Just the IP
nslookup google.com               # Alternative

# Reverse lookup (IP to name)
dig -x 8.8.8.8

# Check which DNS server
cat /etc/resolv.conf
systemd-resolve --status

# ═══════════════════════════════════════════════════════════════════════════
# FIREWALL
# ═══════════════════════════════════════════════════════════════════════════

# List iptables rules
sudo iptables -L -n -v            # Filter table (default)
sudo iptables -t nat -L -n -v     # NAT table
sudo iptables -t mangle -L -n -v  # Mangle table

# Watch packet/byte counters (useful for debugging)
watch -n1 'sudo iptables -L -n -v | head -30'

# Trace packet through iptables (advanced)
sudo iptables -t raw -A PREROUTING -p tcp --dport 8080 -j TRACE
sudo dmesg | grep TRACE

# ═══════════════════════════════════════════════════════════════════════════
# DOCKER NETWORKING
# ═══════════════════════════════════════════════════════════════════════════

# List networks
docker network ls

# Inspect network
docker network inspect bridge

# Container's IP
docker inspect <container> --format '{{.NetworkSettings.IPAddress}}'

# Enter container's network namespace
docker exec <container> ip addr
docker exec <container> ss -tlnp
docker exec <container> cat /etc/resolv.conf

# ═══════════════════════════════════════════════════════════════════════════
# KUBERNETES NETWORKING
# ═══════════════════════════════════════════════════════════════════════════

# Pod networking
kubectl get pods -o wide          # See pod IPs
kubectl exec <pod> -- ip addr
kubectl exec <pod> -- ss -tlnp

# Service endpoints
kubectl get endpoints <service>

# DNS debugging (from a pod)
kubectl exec <pod> -- nslookup kubernetes.default
kubectl exec <pod> -- cat /etc/resolv.conf

# kube-proxy rules
sudo iptables -t nat -L | grep <service-name>
```

---

## Practical Labs

### Lab 1: Trace a Docker Port Mapping

```bash
# Goal: Understand how -p 8081:8080 works

# 1. Run a container
docker run -d --name trace-test -p 8081:8080 nginx

# 2. Find the container IP
docker inspect trace-test --format '{{.NetworkSettings.IPAddress}}'
# Output: 172.17.0.X

# 3. See the iptables NAT rule Docker created
sudo iptables -t nat -L -n | grep 8081
# Output: DNAT tcp -- 0.0.0.0/0 0.0.0.0/0 tcp dpt:8081 to:172.17.0.X:80

# 4. Trace packet flow
sudo tcpdump -i any port 8081 or port 80 -nn &

# 5. Make a request
curl http://localhost:8081/

# 6. Clean up
docker rm -f trace-test
```

### Lab 2: Debug Connection Refused

```bash
# Symptom: curl http://localhost:8080 → Connection refused

# Step 1: Is anything listening?
ss -tlnp | grep 8080
# If nothing → service not running or wrong port

# Step 2: Is it bound to localhost only?
ss -tlnp | grep 8080
# 127.0.0.1:8080 → only localhost can connect
# 0.0.0.0:8080 → anyone can connect

# Step 3: Firewall blocking?
sudo iptables -L INPUT -n -v | grep 8080

# Step 4: Test from correct interface
curl http://127.0.0.1:8080/    # If bound to localhost
curl http://192.168.11.67:8080/ # If bound to specific IP
```

### Lab 3: Why Can't Container Reach Internet?

```bash
# Symptom: Container can't reach external sites

# Step 1: Check DNS
docker exec <container> nslookup google.com
# If fails → DNS issue

# Step 2: Check routing
docker exec <container> ip route
# Should have default gateway

# Step 3: Check NAT rules
sudo iptables -t nat -L POSTROUTING -n -v
# Should see MASQUERADE rule for docker0

# Step 4: Check IP forwarding
cat /proc/sys/net/ipv4/ip_forward
# Should be 1 (enabled)

# Fix IP forwarding if needed
sudo sysctl net.ipv4.ip_forward=1
```

### Lab 4: Capture and Analyze Traffic

```bash
# Goal: See exactly what's happening on the wire

# 1. Start capture
sudo tcpdump -i any -w /tmp/debug.pcap port 8080

# 2. Generate traffic
curl http://localhost:8080/

# 3. Stop capture (Ctrl+C)

# 4. Analyze
tcpdump -r /tmp/debug.pcap -nn -vv

# Or open in Wireshark
wireshark /tmp/debug.pcap
```

---

## Quick Reference Card

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        NETWORKING QUICK REFERENCE                            │
├─────────────────────────────────────────────────────────────────────────────┤
│  What's listening?           │  ss -tlnp                                    │
│  What's using port X?        │  sudo lsof -i :X                             │
│  Is port reachable?          │  nc -zv host port                            │
│  Trace route                 │  traceroute host / mtr host                  │
│  Capture packets             │  sudo tcpdump -i any port X                  │
│  View iptables               │  sudo iptables -L -n -v                      │
│  View NAT rules              │  sudo iptables -t nat -L -n -v               │
│  Docker container IP         │  docker inspect X --format '{{.Network...}}' │
│  Enter container network     │  docker exec X ip addr                       │
│  DNS lookup                  │  dig +short hostname                         │
│  Check IP forwarding         │  cat /proc/sys/net/ipv4/ip_forward           │
│  Interface stats             │  ip -s link show eth0                        │
│  Routing table               │  ip route show                               │
│  Which route for IP?         │  ip route get X.X.X.X                        │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Next Steps

1. **Practice Labs**: Run through each lab on your k8s01 VM
2. **Add to DevOps Stack**:
   - Prometheus node_exporter for network metrics
   - Grafana dashboards for network visualization
3. **Deep Dive Topics**:
   - eBPF/BCC for advanced tracing
   - Calico/Cilium for K8s network policies
   - Service mesh (Istio/Linkerd) for observability
