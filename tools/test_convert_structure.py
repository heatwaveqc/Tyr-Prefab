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
            from native_geometry import construction_bounds
            low,high=construction_bounds(c,origin=a,facing=face)
            self.assertEqual(low,(0,0,0))
            self.assertEqual(high,(2,3,4))
    def test_original_corners_rejected_for_each_authored_face(self):
        from convert_structure import offset
        from native_geometry import validate_construction_bounds
        old={"north":(0,0,4),"east":(0,0,0),"south":(2,0,0),"west":(2,0,4)}
        for face in FACES:
            with self.subTest(face=face):
                anchor,clear=geometry((3,4,5),2,face)
                fixture={"name":"asymmetric regression","clearSpace":clear,
                         "blocks":[{"startingPosition":offset((0,0,0),anchor),
                                    "subBlock":{"startingPosition":offset((2,3,4),anchor)}}],
                         "tileEntities":[{"startingPosition":offset((1,1,2),anchor)}]}
                validate_construction_bounds(fixture)
                clear["startingPosition"]=offset(old[face],anchor)
                with self.assertRaisesRegex(ValueError,"outside native"):
                    validate_construction_bounds(fixture)
    def test_subblocks_and_block_entities_outside_bounds_are_rejected(self):
        from convert_structure import offset
        from native_geometry import validate_construction_bounds
        import copy
        anchor,clear=geometry((3,4,5),2,"north")
        fixture={"name":"containment types","clearSpace":clear,
                 "blocks":[{"startingPosition":offset((0,0,0),anchor)}],"tileEntities":[]}
        for kind in ("sub-block","block-entity"):
            candidate=copy.deepcopy(fixture)
            outside={"startingPosition":offset((3,1,2),anchor)}
            if kind=="sub-block": candidate['blocks'][0]['subBlock']=outside
            else: candidate['tileEntities'].append(outside)
            with self.subTest(kind=kind),self.assertRaisesRegex(ValueError,kind):
                validate_construction_bounds(candidate)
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
