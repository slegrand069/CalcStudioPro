# FUNC04 — Mesures JVM

Mesures réalisées par `IterationPerformanceTest` sur Windows 11 amd64, Java 25.0.2, 8 processeurs logiques exposés à la JVM. Elles incluent la compilation de la définition et son évaluation. Deux échauffements à N=1 000 précèdent une mesure par taille et par expression. Les valeurs sont des mesures ponctuelles, sensibles à la charge de la machine.

| Expression | 1 000 itérations | 10 000 itérations | 100 000 itérations |
|---|---:|---:|---:|
| `SUM(i,1,N,i)` | 2,2498 ms | 9,1376 ms | 84,1718 ms |
| `SUM(i,1,N,i^2)` | 2,3883 ms | 8,5799 ms | 112,1706 ms |
| `ITERATE(i,1,N,0,ACC+i)` | 2,3615 ms | 11,4483 ms | 64,8970 ms |

La somme imbriquée `SUM(i,1,100,SUM(j,1,100,i+j))` réalise 10 100 itérations en 3,9805 ms. Aucun budget n’a été dépassé avec les plafonds de mesure de 10 000 000 itérations, 100 000 000 étapes et 120 secondes.

L’annulation d’une somme de 10 000 000 termes a été demandée après au moins 1 000 itérations. Le délai mesuré entre le signal et la fin du thread est de 0,2802 ms. Il inclut l’ordonnancement du thread.

Reproduction avec `.\gradlew.bat :app:testDebugUnitTest --tests "*IterationPerformanceTest" --offline --rerun-tasks`. Les valeurs brutes sont émises dans le XML JUnit de `IterationPerformanceTest`.

Ces mesures JVM ne prédisent pas les performances du Xiaomi. La validation physique est consignée dans [le rapport](FUNC04-Rapport.md).
