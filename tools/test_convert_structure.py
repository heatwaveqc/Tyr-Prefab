import gzip, tempfile, unittest
from pathlib import Path
import nbtlib as n
from convert_structure import convert,geometry,inverse,FACES
class ConversionTests(unittest.TestCase):
    def test_geometry(self):
        for face in ("north","east","south","west"):
            a,c=geometry((3,4,5),2,face)
            self.assertEqual(c["shape"]["height"],3)
            self.assertEqual(c["shape"]["width"]*c["shape"]["length"],15)
            self.assertEqual(inverse(c["startingPosition"])[1],-2)
            # Prefab PositionOffset uses authored.opposite()==placement facing for identity.
            # Check all four native clear corners cover the exact NBT box.
            start=tuple(x+y for x,y in zip(inverse(c["startingPosition"]),a))
            fx,fz=FACES[face]
            ccw=(-fz,fx)
            end=(start[0]+ccw[0]*(c["shape"]["width"]-1)+fx*(c["shape"]["length"]-1),
                 start[1]+c["shape"]["height"],
                 start[2]+ccw[1]*(c["shape"]["width"]-1)+fz*(c["shape"]["length"]-1))
            self.assertEqual(tuple(min(x,y) for x,y in zip(start,end)),(0,0,0))
            self.assertEqual(tuple(max(x,y) for x,y in zip(start,end)),(2,3,4))
    def test_sparse_furnished(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/"test.nbt"
            def pos(*v):return n.List[n.Int](v)
            f=n.File({"DataVersion":n.Int(3955),"size":pos(3,2,3),
                "palette":n.List[n.Compound]([{"Name":n.String("minecraft:air")},{"Name":n.String("minecraft:chest"),"Properties":n.Compound({"facing":n.String("north")})}]),
                "blocks":n.List[n.Compound]([{"pos":pos(0,0,0),"state":n.Int(0)},{"pos":pos(1,1,1),"state":n.Int(1),"nbt":n.Compound({"id":n.String("minecraft:chest"),"Items":n.List[n.Compound]([{"id":n.String("minecraft:stick"),"count":n.Int(2),"Slot":n.Byte(0)}])})}]),
                "entities":n.List[n.Compound]()})
            f.save(p,gzipped=True)
            data,report=convert(p,"Fixture",0,"north")
            self.assertEqual((report["nonair"],report["explicit_air"],report["omitted"],report["block_entities"]),(1,1,16,1))
            self.assertIn(b"Slot:0b",gzip.decompress(data))
if __name__=="__main__": unittest.main()
