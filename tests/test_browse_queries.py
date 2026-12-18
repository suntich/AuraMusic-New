"""Exercise production Room SELECTs on SQLite; independent of device/rendering tests."""
import re
import sqlite3
import unittest
from pathlib import Path

DAO = (Path(__file__).resolve().parents[1] / 'app/src/main/java/com/aura/music/data/AuraDatabase.kt').read_text()


def query(section, method):
    block = DAO.split('interface ' + section + ' {', 1)[1].split('\n}', 1)[0]
    return re.search(r'@Query\("([^"\n]+)"\)\s+fun ' + method + r'\(', block).group(1)


class BrowseQueries(unittest.TestCase):
    def test_mixed_library(self):
        db = sqlite3.connect(':memory:')
        self.addCleanup(db.close)
        db.executescript('''
          CREATE TABLE tracks (id PRIMARY KEY, sourceType, albumKey, addedAtMs);
          CREATE INDEX source ON tracks(sourceType);
          CREATE TABLE albums (albumKey PRIMARY KEY,updatedAtMs);
          CREATE TABLE playlists (id PRIMARY KEY,createdAtMs);
          CREATE TABLE playlist_tracks (playlistId,trackId,position);
          INSERT INTO albums VALUES ('shared',0), ('only_cloud',1);
          INSERT INTO playlists VALUES ('mixed',1), ('empty',0), ('remote',2);
          INSERT INTO tracks VALUES ('l','LOCAL','shared',1),('c','ONLINE','shared',2),('c2','ONLINE','only_cloud',3);
          INSERT INTO playlist_tracks VALUES ('mixed','c',0),('mixed','l',1),('remote','c2',0);
        ''')
        db.executemany('INSERT INTO tracks VALUES (?,?,?,?)', ((str(i),'LOCAL' if i % 2 else 'ONLINE','shared',i) for i in range(10000)))
        for source in ('LOCAL','ONLINE'):
            rows = db.execute(query('TrackDao','observeTracksBySource'),{'sourceType':source}).fetchall()
            self.assertEqual({r[1] for r in rows},{source})
            self.assertEqual(len(rows),5001 if source=='LOCAL' else 5002)
            albums = db.execute(query('AlbumDao','observeBySource'),{'source':source}).fetchall()
            self.assertEqual({r[0] for r in albums},{'shared'} if source=='LOCAL' else {'shared','only_cloud'})
            lists = db.execute(query('PlaylistDao','observeBySource'),{'source':source}).fetchall()
            self.assertEqual({r[0] for r in lists},{'mixed','empty'} if source=='LOCAL' else {'mixed','remote'})
            members = db.execute(query('PlaylistDao','observeMembers'),{'id':'mixed','source':source}).fetchall()
            self.assertEqual([r[0] for r in members],['l'] if source=='LOCAL' else ['c'])
            self.assertEqual(dict(db.execute(query('PlaylistDao','observeCounts'),{'source':source}))['mixed'],1)


if __name__ == '__main__':
    unittest.main()
