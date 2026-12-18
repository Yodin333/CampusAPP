package com.campusdesk.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.campusdesk.app.R;
import com.campusdesk.app.shield.DoomscrollShieldService;
import com.campusdesk.app.shield.NotificationHelper;
import com.campusdesk.app.shield.RealityReminderWorker;
import com.campusdesk.app.ui.dashboard.DashboardFragment;
import com.campusdesk.app.ui.expenses.ExpensesFragment;
import com.campusdesk.app.ui.future.FutureSelfFragment;
import com.campusdesk.app.ui.notes.NotesFragment;
import com.campusdesk.app.ui.settings.SettingsFragment;
import com.campusdesk.app.ui.study.StudyFragment;
import com.campusdesk.app.ui.wheel.FateWheelFragment;
import com.campusdesk.app.util.PrefsManager;
import com.campusdesk.app.util.ThemeHelper;
import com.campusdesk.app.viewmodel.CampusViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    public interface CampusNavigator {
        void switchTab(int menuItemId);
        void openSecondary(Fragment fragment, String title);
        void openFateWheel();
        void openFutureSelf();
        void openSettings();
        void openNotesWithId(long noteId);
        void startPomodoroQuick();
    }

    private static final String STATE_SELECTED_TAB = "selected_tab";
    private MaterialToolbar topAppBar;
    private BottomNavigationView bottomNav;
    private View bottomNavDivider;
    private CampusViewModel viewModel;
    private int currentTabId = R.id.nav_dashboard;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(ThemeHelper.wrapContextWithFontScale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyNightMode(this);
        ThemeHelper.applyAccentOverlay(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View appBarLayout = findViewById(R.id.app_bar_layout);
        if (appBarLayout != null) {
            final int baseTopPadding = appBarLayout.getPaddingTop();
            ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, windowInsets) -> {
                Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        v.getPaddingLeft(),
                        baseTopPadding + systemBars.top,
                        v.getPaddingRight(),
                        v.getPaddingBottom()
                );
                return windowInsets;
            });
        }

        NotificationHelper.ensureChannels(this);
        viewModel = new ViewModelProvider(this).get(CampusViewModel.class);

        topAppBar = findViewById(R.id.top_app_bar);
        bottomNav = findViewById(R.id.bottom_navigation);
        bottomNavDivider = findViewById(R.id.bottom_nav_divider);

        setupTopBar();
        setupBottomNav();

        getSupportFragmentManager().addOnBackStackChangedListener(this::syncChromeWithBackStack);

        if (savedInstanceState == null) {
            currentTabId = R.id.nav_dashboard;
            showPrimaryTab(currentTabId);
            handleIntentNavigation(getIntent());
        } else {
            currentTabId = savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_dashboard);
            syncChromeWithBackStack();
        }

        // Start Reality Reminder schedule if enabled
        if (PrefsManager.getInstance(this).isNotifRealityEnabled()) {
            RealityReminderWorker.schedulePeriodic(this);
        }
        // Keep Focus Shield state honest on app launch
        if (PrefsManager.getInstance(this).isShieldEnabled()) {
            DoomscrollShieldService.startIfPermitted(this);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntentNavigation(intent);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_TAB, currentTabId);
    }

    private void setupTopBar() {
        topAppBar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.menu_reality_check) {
                startActivity(new Intent(this, RealityCheckActivity.class));
                return true;
            } else if (id == R.id.menu_settings) {
                openSecondaryFragment(new SettingsFragment(), getString(R.string.action_settings));
                return true;
            }
            return false;
        });
        topAppBar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    private void setupBottomNav() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            clearSecondaryBackStack();
            currentTabId = id;
            showPrimaryTab(id);
            return true;
        });
    }

    private void showPrimaryTab(int menuId) {
        Fragment fragment;
        String title;
        if (menuId == R.id.nav_study) {
            fragment = new StudyFragment();
            title = "StudyBoard";
        } else if (menuId == R.id.nav_notes) {
            fragment = new NotesFragment();
            title = "Notes";
        } else if (menuId == R.id.nav_expenses) {
            fragment = new ExpensesFragment();
            title = "Expenses";
        } else {
            fragment = new DashboardFragment();
            title = getString(R.string.app_name);
        }
        topAppBar.setTitle(title);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment, "tab_" + menuId)
                .commit();
        syncChromeWithBackStack();
    }

    private void clearSecondaryBackStack() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
    }

    public void openSecondaryFragment(Fragment fragment, String title) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(title)
                .commit();
        topAppBar.setTitle(title);
        topAppBar.setNavigationIcon(R.drawable.ic_arrow_back);
        bottomNav.setVisibility(View.GONE);
        bottomNavDivider.setVisibility(View.GONE);
    }

    private void syncChromeWithBackStack() {
        int count = getSupportFragmentManager().getBackStackEntryCount();
        if (count == 0) {
            topAppBar.setNavigationIcon(null);
            bottomNav.setVisibility(View.VISIBLE);
            bottomNavDivider.setVisibility(View.VISIBLE);
            if (currentTabId == R.id.nav_study) topAppBar.setTitle("StudyBoard");
            else if (currentTabId == R.id.nav_notes) topAppBar.setTitle("Notes");
            else if (currentTabId == R.id.nav_expenses) topAppBar.setTitle("Expenses");
            else topAppBar.setTitle(getString(R.string.app_name));
        } else {
            FragmentManager.BackStackEntry entry = getSupportFragmentManager().getBackStackEntryAt(count - 1);
            topAppBar.setTitle(entry.getName() != null ? entry.getName() : getString(R.string.app_name));
            topAppBar.setNavigationIcon(R.drawable.ic_arrow_back);
            bottomNav.setVisibility(View.GONE);
            bottomNavDivider.setVisibility(View.GONE);
        }
    }

    private void handleIntentNavigation(Intent intent) {
        if (intent == null) return;
        String target = intent.getStringExtra(NotificationHelper.EXTRA_NAV_TARGET);
        long targetId = intent.getLongExtra(NotificationHelper.EXTRA_TARGET_ID, -1L);
        boolean triggerPomodoro = intent.getBooleanExtra(NotificationHelper.EXTRA_TRIGGER_POMODORO, false);

        if ("STUDY".equals(target)) {
            bottomNav.setSelectedItemId(R.id.nav_study);
        } else if ("NOTES".equals(target)) {
            openNotesWithId(targetId);
        } else if ("EXPENSES".equals(target)) {
            bottomNav.setSelectedItemId(R.id.nav_expenses);
        } else if ("FUTURE_SELF".equals(target)) {
            openSecondaryFragment(new FutureSelfFragment(), getString(R.string.action_future_self));
        } else if ("WHEEL".equals(target)) {
            openSecondaryFragment(new FateWheelFragment(), getString(R.string.action_fate_wheel));
        } else if ("SETTINGS".equals(target)) {
            openSecondaryFragment(new SettingsFragment(), getString(R.string.action_settings));
        } else if ("DASHBOARD".equals(target) || triggerPomodoro) {
            bottomNav.setSelectedItemId(R.id.nav_dashboard);
            if (triggerPomodoro) {
                getSupportFragmentManager().executePendingTransactions();
                Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                if (current instanceof DashboardFragment) {
                    ((DashboardFragment) current).startPomodoroExternal();
                }
            }
        }
    }

    public void openNotesWithId(long noteId) {
        clearSecondaryBackStack();
        currentTabId = R.id.nav_notes;
        bottomNav.getMenu().findItem(R.id.nav_notes).setChecked(true);
        NotesFragment nf = NotesFragment.newInstance(noteId);
        topAppBar.setTitle("Notes");
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, nf, "tab_" + R.id.nav_notes)
                .commit();
        syncChromeWithBackStack();
    }

    public CampusNavigator getNavigator() {
        return new CampusNavigator() {
            @Override
            public void switchTab(int menuItemId) {
                bottomNav.setSelectedItemId(menuItemId);
            }

            @Override
            public void openSecondary(Fragment fragment, String title) {
                openSecondaryFragment(fragment, title);
            }

            @Override
            public void openFateWheel() {
                openSecondaryFragment(new FateWheelFragment(), getString(R.string.action_fate_wheel));
            }

            @Override
            public void openFutureSelf() {
                openSecondaryFragment(new FutureSelfFragment(), getString(R.string.action_future_self));
            }

            @Override
            public void openSettings() {
                openSecondaryFragment(new SettingsFragment(), getString(R.string.action_settings));
            }

            @Override
            public void openNotesWithId(long noteId) {
                MainActivity.this.openNotesWithId(noteId);
            }

            @Override
            public void startPomodoroQuick() {
                bottomNav.setSelectedItemId(R.id.nav_dashboard);
                bottomNav.post(() -> {
                    Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                    if (current instanceof DashboardFragment) {
                        ((DashboardFragment) current).startPomodoroExternal();
                    }
                });
            }
        };
    }
}
