package app.mounir.prayer;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Offline city search: works in Arabic, English or any script the list carries. */
public class CityPickerActivity extends Activity {

    private EditText search;
    private ListView results;
    private TextView empty;
    private Adapter adapter;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_city);

        search = (EditText) findViewById(R.id.search);
        results = (ListView) findViewById(R.id.results);
        empty = (TextView) findViewById(R.id.empty);

        findViewById(R.id.back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        adapter = new Adapter();
        results.setAdapter(adapter);
        results.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                City city = adapter.items.get(position);
                Prefs.setCity(CityPickerActivity.this, city);
                finish();
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                runSearch(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        runSearch("");
    }

    private void runSearch(String query) {
        Cities.load(this);
        String lang = Prefs.effectiveLang(this);
        List<City> found;
        if (query.trim().length() == 0) {
            found = Cities.search(Cities.defaultCity() == null ? "cairo" : "cairo", lang, 40);
        } else {
            found = Cities.search(query, lang, 60);
        }
        adapter.items = new ArrayList<City>(found);
        adapter.notifyDataSetChanged();
        empty.setVisibility(found.isEmpty() ? View.VISIBLE : View.GONE);
        results.setVisibility(found.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private class Adapter extends BaseAdapter {
        List<City> items = new ArrayList<City>();

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_city, parent, false);
            City c = items.get(position);
            String lang = Prefs.effectiveLang(CityPickerActivity.this);
            ((TextView) row.findViewById(R.id.city_name)).setText(c.name(lang));
            ((TextView) row.findViewById(R.id.city_detail)).setText(
                    Cities.country(c.cc, lang) + " · " + c.tz);
            return row;
        }
    }
}
