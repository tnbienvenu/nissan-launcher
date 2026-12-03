package com.optimum.nissanlauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView

/** Tiroir : toutes les applications, avec recherche. */
class AppDrawerActivity : Activity() {

    private var allApps: List<AppEntry> = emptyList()
    private var shown: List<AppEntry> = emptyList()
    private lateinit var adapter: BaseAdapter

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(MainActivity.frenchContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drawer)

        val grid = findViewById<GridView>(R.id.grid)
        val search = findViewById<EditText>(R.id.search)
        findViewById<View>(R.id.btnClose).setOnClickListener { finish() }

        allApps = Apps.list(this)
        shown = allApps

        adapter = object : BaseAdapter() {
            override fun getCount(): Int = shown.size
            override fun getItem(position: Int): Any = shown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val view = convertView ?: layoutInflater.inflate(R.layout.item_app, parent, false)
                val entry = shown[position]
                view.findViewById<ImageView>(R.id.icon).setImageDrawable(entry.icon)
                view.findViewById<TextView>(R.id.label).text = entry.label
                return view
            }
        }
        grid.adapter = adapter

        grid.setOnItemClickListener { _, _, position, _ ->
            if (Apps.launch(this, shown[position].packageName)) finish()
        }
        grid.setOnItemLongClickListener { _, _, position, _ ->
            val uri = Uri.parse("package:" + shown[position].packageName)
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
            true
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString()?.trim().orEmpty()
                shown = if (query.isEmpty()) allApps
                else allApps.filter { it.label.contains(query, ignoreCase = true) }
                adapter.notifyDataSetChanged()
            }
        })
    }
}
