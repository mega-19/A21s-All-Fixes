import android.os.PersistableBundle;
import java.io.FileOutputStream;

public final class GenCc {
    public static void main(String[] args) throws Exception {
        PersistableBundle b = new PersistableBundle();
        b.putBoolean("carrier_volte_available_bool", true);
        b.putBoolean("carrier_volte_provisioned_bool", true);
        b.putString("__carrier_config_package_version__", "1");
        String out = args.length > 0 ? args[0] : "/data/local/tmp/carrierconfig-override-gen.xml";
        FileOutputStream fos = new FileOutputStream(out);
        b.writeToStream(fos);
        fos.flush();
        fos.close();
        System.out.println("GENCC_OK " + out);
        System.out.flush();
    }
}
