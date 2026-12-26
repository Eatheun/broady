import struct, sys, time
b = lambda v: struct.unpack("<q", struct.pack("<d", float(v)))[0]
print('<int name="temp" value="21" />\n<int name="code" value="2" />\n<boolean name="day" value="true" />\n'
      '<long name="at" value="%d" />\n<long name="lat" value="%d" />\n<long name="lon" value="%d" />'
      % (time.time() * 1000, b(sys.argv[1]), b(sys.argv[2])))
