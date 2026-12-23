import os
import struct
import tempfile
import unittest
import zipfile

import measure_size


def dex_header(fields, methods, class_defs):
    header = bytearray(0x70)
    header[:8] = b"dex\n035\x00"
    struct.pack_into("<I", header, 0x50, fields)
    struct.pack_into("<I", header, 0x58, methods)
    struct.pack_into("<I", header, 0x60, class_defs)
    return bytes(header)


class MeasureSizeTest(unittest.TestCase):
    def test_dex_counts_reads_the_header(self):
        self.assertEqual(measure_size.dex_counts(dex_header(7, 65536, 123)), (7, 65536, 123))

    def test_dex_counts_rejects_other_files(self):
        with self.assertRaises(ValueError):
            measure_size.dex_counts(b"PK\x03\x04" + bytes(0x70))
        with self.assertRaises(ValueError):
            measure_size.dex_counts(b"dex\n")

    def test_apk_dex_counts_adds_every_dex_and_ignores_other_entries(self):
        with tempfile.TemporaryDirectory() as directory:
            path = os.path.join(directory, "a.apk")
            with zipfile.ZipFile(path, "w") as apk:
                apk.writestr("classes.dex", dex_header(1, 2, 3))
                apk.writestr("classes2.dex", dex_header(10, 20, 30))
                apk.writestr("assets/classes.dex", dex_header(100, 200, 300))
            self.assertEqual(measure_size.apk_dex_counts(path), (11, 22, 33))

    def test_dagger_generated_class_names(self):
        for name in (
            "DaggerApplicationComponent$ApplicationComponentImpl.class",
            "LoginViewModel_Factory.class",
            "ApplicationModule_ProvideNavigatorFactory.class",
            "PushMessageHandler_MembersInjector.class",
        ):
            self.assertTrue(measure_size.is_di_class(name), name)

    def test_metro_generated_class_names(self):
        for name in (
            "LoginViewModel$$$MetroFactory.class",
            "ApplicationComponent$$$MetroGraph$Factory.class",
            "PushMessageHandler$$$MetroMembersInjector.class",
            "ViewModelModule$BindsMirror.class",
            "ApplicationComponent$Impl.class",
        ):
            self.assertTrue(measure_size.is_di_class(name), name)

    def test_application_class_names_are_not_counted(self):
        for name in ("ViewModelFactory.class", "HttpClientFactory.class", "ApplicationModule.class"):
            self.assertFalse(measure_size.is_di_class(name), name)


if __name__ == "__main__":
    unittest.main()
