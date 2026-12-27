package local.offrsfix;

import android.app.Activity;
import android.os.Bundle;

/** Opened once after installation: Android delivers boot events only to apps that have been started. */
public class StartActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        finish();
    }
}
