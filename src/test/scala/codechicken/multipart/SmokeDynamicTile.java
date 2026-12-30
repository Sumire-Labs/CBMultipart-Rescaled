package codechicken.multipart;

/** Java trait fixture. javac compiles these string concatenations to invokedynamic. */
public class SmokeDynamicTile extends TileMultipart {
    public String label(int count) {
        return "parts:" + count;
    }

    // The inherited call makes the compiler find "this" beneath the invokedynamic result.
    public boolean differsFrom(int count) {
        return !equals("parts:" + count);
    }
}
