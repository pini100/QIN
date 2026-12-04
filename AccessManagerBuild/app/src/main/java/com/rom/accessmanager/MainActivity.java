package com.rom.accessmanager;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private ListView listView;
    private TextView emptyView;
    private ServiceAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        listView = (ListView) findViewById(R.id.list);
        emptyView = (TextView) findViewById(R.id.empty);
        listView.setEmptyView(emptyView);
        adapter = new ServiceAdapter(this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                toggle(adapter.getItem(position));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        AccessibilityManager am =
                (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> installed = am.getInstalledAccessibilityServiceList();
        Set<String> enabled = getEnabledServices();

        adapter.clear();
        for (AccessibilityServiceInfo info : installed) {
            ResolveInfo ri = info.getResolveInfo();
            ComponentName cn = new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name);
            adapter.add(new Entry(info, cn.flattenToString(),
                    enabled.contains(cn.flattenToString())));
        }
        adapter.notifyDataSetChanged();
    }

    /** Reads the enabled services, normalized to ComponentName.flattenToString() */
    private Set<String> getEnabledServices() {
        Set<String> result = new LinkedHashSet<String>();
        String value = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (!TextUtils.isEmpty(value)) {
            for (String s : value.split(":")) {
                ComponentName cn = ComponentName.unflattenFromString(s);
                if (cn != null) {
                    result.add(cn.flattenToString());
                }
            }
        }
        return result;
    }

    private void toggle(Entry entry) {
        Set<String> enabled = getEnabledServices();
        if (entry.enabled) {
            enabled.remove(entry.flatName);
        } else {
            enabled.add(entry.flatName);
        }
        try {
            ContentResolver cr = getContentResolver();
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    TextUtils.join(":", enabled));
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED,
                    enabled.isEmpty() ? 0 : 1);
        } catch (SecurityException e) {
            Toast.makeText(this, R.string.no_permission, Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    // ---------------------------------------------------------------

    private static class Entry {
        final AccessibilityServiceInfo info;
        final String flatName;
        final boolean enabled;

        Entry(AccessibilityServiceInfo info, String flatName, boolean enabled) {
            this.info = info;
            this.flatName = flatName;
            this.enabled = enabled;
        }
    }

    private static class ServiceAdapter extends ArrayAdapter<Entry> {
        private final LayoutInflater inflater;
        private final PackageManager pm;

        ServiceAdapter(Context context) {
            super(context, 0, new ArrayList<Entry>());
            inflater = LayoutInflater.from(context);
            pm = context.getPackageManager();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView : inflater.inflate(R.layout.row, parent, false);
            Entry e = getItem(position);
            ResolveInfo ri = e.info.getResolveInfo();

            ((ImageView) row.findViewById(R.id.icon)).setImageDrawable(ri.loadIcon(pm));
            ((TextView) row.findViewById(R.id.title)).setText(ri.loadLabel(pm));
            ((TextView) row.findViewById(R.id.subtitle)).setText(e.flatName);
            ((Switch) row.findViewById(R.id.toggle)).setChecked(e.enabled);
            return row;
        }
    }
}
