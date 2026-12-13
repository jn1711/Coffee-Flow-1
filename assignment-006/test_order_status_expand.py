"""Check that old writers keep working after the planned Expand migration."""

from contextlib import closing
from pathlib import Path
import sqlite3
import unittest


MIGRATION = Path(__file__).with_name("migrations") / "001_expand_order_status.sql"


class OrderStatusExpandTest(unittest.TestCase):
    def test_old_orders_and_writers_survive_schema_expansion(self):
        with closing(sqlite3.connect(":memory:")) as database:
            database.execute(
                "CREATE TABLE orders (id INTEGER PRIMARY KEY, status VARCHAR(32) NOT NULL)"
            )
            database.execute("INSERT INTO orders (id, status) VALUES (1, 'NEW')")

            database.executescript(MIGRATION.read_text(encoding="utf-8"))

            self.assertEqual(
                database.execute("SELECT status, order_status FROM orders WHERE id = 1").fetchone(),
                ("NEW", None),
            )
            transition = database.execute(
                "UPDATE orders SET status = 'PREPARING' WHERE id = 1 AND status = 'NEW'"
            )
            self.assertEqual(transition.rowcount, 1)
            database.execute("INSERT INTO orders (id, status) VALUES (2, 'NEW')")
            self.assertEqual(
                database.execute("SELECT status, order_status FROM orders ORDER BY id").fetchall(),
                [("PREPARING", None), ("NEW", None)],
            )


if __name__ == "__main__":
    unittest.main(verbosity=2)
