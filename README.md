# Distributed KV Store (Java)

Mini distributed key-value store with consistent hashing,
replication (RF=2), write-ahead log recovery, and
request-ID based duplicate handling.

## Run
```
cd server
javac *.java
java Server 9090      (repeat in new terminals for 9091, 9092)

cd client
javac *.java
java Client
```
Commands: put <k> <v> | get <k> | del <k> | exit