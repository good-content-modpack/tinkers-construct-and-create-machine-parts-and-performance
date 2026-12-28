"""Validate and decode the bounded, noninterlaced RGB/RGBA PNGs produced by Minecraft."""
import struct
import zlib

PNG = b'\x89PNG\r\n\x1a\n'
MAX_BYTES = 48 * 1024**2
MAX_PIXELS = 16 * 1024**2


def decode_capture(path):
    with path.open('rb') as stream:
        data = stream.read(MAX_BYTES + 1)
    if not 5000 <= len(data) <= MAX_BYTES or not data.startswith(PNG):
        raise ValueError('missing real-size PNG capture')
    offset, width, height, channels = len(PNG), 0, 0, 0
    compressed = bytearray()
    closed_data = False
    while offset + 12 <= len(data):
        size, kind = struct.unpack_from('>I4s', data, offset)
        end = offset + 8 + size
        if end + 4 > len(data) or zlib.crc32(memoryview(data)[offset + 4:end]) != struct.unpack_from('>I', data, end)[0]:
            raise ValueError('truncated PNG or chunk CRC mismatch')
        payload = memoryview(data)[offset + 8:end]
        offset = end + 4
        if not width and kind != b'IHDR':
            raise ValueError('missing PNG header')
        if kind == b'IHDR':
            if width or size != 13:
                raise ValueError('invalid PNG header')
            width, height, depth, color, compression, filtering, interlace = struct.unpack('>IIBBBBB', payload)
            if not (320 <= width <= 16384 and 180 <= height <= 16384 and width * height <= MAX_PIXELS):
                raise ValueError('placeholder-sized or oversized capture')
            if depth != 8 or color not in (2, 6) or any((compression, filtering, interlace)):
                raise ValueError('unsupported Minecraft screenshot encoding')
            channels = 3 if color == 2 else 4
        elif kind == b'IDAT':
            if closed_data:
                raise ValueError('nonconsecutive PNG image data')
            compressed.extend(payload)
        elif kind == b'IEND':
            if size or offset != len(data) or not compressed:
                raise ValueError('invalid PNG terminator')
            break
        else:
            if not kind[0] & 32 and kind != b'PLTE':
                raise ValueError('unsupported critical PNG chunk')
            closed_data |= bool(compressed)
    else:
        raise ValueError('missing PNG terminator')

    stride = width * channels
    expected = height * (stride + 1)
    decoder = zlib.decompressobj()
    try:
        raw = decoder.decompress(compressed, expected + 1)
    except zlib.error as error:
        raise ValueError('invalid PNG image data') from error
    if len(raw) != expected or not decoder.eof or decoder.unused_data or decoder.unconsumed_tail:
        raise ValueError('PNG image data is incomplete or exceeds its dimensions')
    prior = bytearray(stride)
    for pos in range(0, len(raw), stride + 1):
        method = raw[pos]
        row = bytearray(raw[pos + 1:pos + 1 + stride])
        if method > 4:
            raise ValueError('invalid PNG scanline filter')
        if method:
            for i in range(stride):
                left = row[i - channels] if i >= channels else 0
                above = prior[i]
                corner = prior[i - channels] if i >= channels else 0
                if method == 1:
                    prediction = left
                elif method == 2:
                    prediction = above
                elif method == 3:
                    prediction = (left + above) // 2
                else:
                    estimate = left + above - corner
                    dl, da, dc = abs(estimate - left), abs(estimate - above), abs(estimate - corner)
                    prediction = left if dl <= da and dl <= dc else (above if da <= dc else corner)
                row[i] = (row[i] + prediction) & 255
        prior = row
    return width, height
