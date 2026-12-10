"""Tests for scripts/anonymize-settings.py (#249): python3 -m unittest discover -s scripts"""
import importlib.util
import json
import pathlib
import unittest

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("anonymize_settings", HERE / "anonymize-settings.py")
anonymize_settings = importlib.util.module_from_spec(spec)
spec.loader.exec_module(anonymize_settings)

MAPS = {"packageName": "org.maps", "activityName": "org.maps.Main", "userSerial": 0}
CHAT = {"packageName": "org.chat", "activityName": "org.chat.Main", "userSerial": 0}
CHAT_WORK = {"packageName": "org.chat", "activityName": "org.chat.Main", "userSerial": 10}
CHAT_CALL = {"packageName": "org.chat", "activityName": "org.chat.Call", "userSerial": 0}


def written(settings):
    return json.dumps(settings, separators=(",", ":"), ensure_ascii=False)


class AnonymizeSettingsTest(unittest.TestCase):
    def test_the_same_app_gets_the_same_name_everywhere_and_the_layout_stays(self):
        text = written(
            {
                "favorites": [MAPS, CHAT],
                "hidden": [CHAT_WORK, CHAT_CALL],
                "timeLimits": {"limits": [{"app": MAPS, "minutes": 60}]},
                "groups": {"groups": [{"name": "Spiele", "apps": [CHAT]}]},
            }
        )

        out = anonymize_settings.anonymize(text)

        self.assertEqual(
            {
                "favorites": [
                    {"packageName": "com.example.app1", "activityName": "com.example.app1.Main", "userSerial": 0},
                    {"packageName": "com.example.app2", "activityName": "com.example.app2.Main", "userSerial": 0},
                ],
                "hidden": [
                    {"packageName": "com.example.app2", "activityName": "com.example.app2.Main", "userSerial": 10},
                    {"packageName": "com.example.app2", "activityName": "com.example.app2.Main2", "userSerial": 0},
                ],
                "timeLimits": {
                    "limits": [
                        {
                            "app": {
                                "packageName": "com.example.app1",
                                "activityName": "com.example.app1.Main",
                                "userSerial": 0,
                            },
                            "minutes": 60,
                        }
                    ]
                },
                "groups": {
                    "groups": [
                        {
                            "name": "Spiele",
                            "apps": [
                                {
                                    "packageName": "com.example.app2",
                                    "activityName": "com.example.app2.Main",
                                    "userSerial": 0,
                                }
                            ],
                        }
                    ]
                },
            },
            json.loads(out),
        )
        self.assertEqual(written(json.loads(out)), out)

    def test_the_place_becomes_berlin(self):
        text = written(
            {"weather": {"place": {"name": "Ulm", "region": "BW", "country": "DE", "latitude": 48.4, "longitude": 10}}}
        )

        place = json.loads(anonymize_settings.anonymize(text))["weather"]["place"]

        self.assertEqual(anonymize_settings.PLACE, place)

    def test_a_file_the_app_did_not_write_is_refused(self):
        with self.assertRaises(ValueError):
            anonymize_settings.anonymize('{"favorites": []}')


if __name__ == "__main__":
    unittest.main()
