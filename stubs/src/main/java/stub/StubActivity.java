package stub;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Application factice de test : affiche seulement son nom. */
public class StubActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView view = new TextView(this);
        view.setText(getApplicationInfo().loadLabel(getPackageManager()));
        view.setTextSize(32f);
        setContentView(view);
    }
}
