/*!40101 SET NAMES utf8mb4 */;
-- Two demo profiles with different habits. A demo feature only: no passwords.
-- Asha swaps ie/ei. Ben swaps er/re. For the new typo "wierd" they get different first suggestions.
-- confusion_stats must equal what typo_log produces (a unit test checks this).
USE lexiprint;
INSERT INTO profiles (id, name) VALUES (1, 'Asha'), (2, 'Ben');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (1, 'recieve', 'receive');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (1, 'cieling', 'ceiling');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (1, 'decieve', 'deceive');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (2, 'fier', 'fire');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (2, 'hier', 'hire');
INSERT INTO typo_log (profile_id, typed, chosen) VALUES (2, 'wier', 'wire');
INSERT INTO confusion_stats VALUES (1, 'TRANSPOSE', 'ie', 'ei', 3);
INSERT INTO confusion_stats VALUES (2, 'TRANSPOSE', 'er', 're', 3);
