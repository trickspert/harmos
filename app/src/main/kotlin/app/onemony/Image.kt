package app.onemony

/** native/image.cc: takes the files out of an image of a file system. */
object Image {
    init { System.loadLibrary("image") }
    interface Ear { fun at(bytes: Long, name: String): Boolean }
    /** One folder `from` of the image (or all of it), laid down below `out` as `as_`; `skip`: paths to leave out, one a line. Gives what went wrong, or nothing. */
    @JvmStatic external fun unpack(fd: Int, from: String, as_: String, out: String, skip: String, ear: Ear): String
}
