package com.danielzapirtan.goldbach;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.util.AtomicFile;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final BigInteger MINIMUM = BigInteger.valueOf(5);
    private static final BigInteger THREE = BigInteger.valueOf(3);

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean pauseRequested = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private CheckpointStore checkpointStore;
    private EditText numberInput;
    private Button startButton;
    private Button pauseButton;
    private TextView statusView;
    private String savedInput = "";
    private BigInteger savedCandidate;
    private volatile boolean searchRunning;
    private volatile boolean activityDestroyed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        checkpointStore = new CheckpointStore(new File(getFilesDir(), "goldbach"));
        buildLayout();
        startButton.setEnabled(false);
        statusView.setText(R.string.loading);

        executor.execute(() -> {
            try {
                Checkpoint checkpoint = checkpointStore.load();
                mainHandler.post(() -> {
                    if (activityDestroyed) {
                        return;
                    }
                    savedInput = checkpoint.input;
                    savedCandidate = checkpoint.candidate;
                    numberInput.setText(savedInput);
                    startButton.setEnabled(true);
                    if (savedCandidate != null) {
                        statusView.setText(getString(
                                R.string.saved_progress, savedCandidate.toString()));
                    } else {
                        statusView.setText(R.string.initial_status);
                    }
                });
            } catch (IOException exception) {
                mainHandler.post(() -> {
                    if (!activityDestroyed) {
                        startButton.setEnabled(true);
                        statusView.setText(getString(
                                R.string.load_error, exception.getMessage()));
                    }
                });
            }
        });
    }

    private void buildLayout() {
        int padding = dp(20);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding, padding, padding);
        content.setBackgroundColor(0xFFF4F6F8);
        scrollView.addView(content);

        TextView title = new TextView(this);
        title.setText(R.string.title);
        title.setTextColor(0xFF17212B);
        title.setTextSize(26);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(title, matchWrap());

        TextView intro = new TextView(this);
        intro.setText(R.string.intro);
        intro.setTextColor(0xFF425466);
        intro.setTextSize(16);
        addTopMargin(content, intro, 8);

        TextView label = new TextView(this);
        label.setText(R.string.input_label);
        label.setTextColor(0xFF17212B);
        label.setTextSize(16);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        addTopMargin(content, label, 24);

        numberInput = new EditText(this);
        numberInput.setId(View.generateViewId());
        label.setLabelFor(numberInput.getId());
        numberInput.setSingleLine(false);
        numberInput.setMinLines(1);
        numberInput.setMaxLines(5);
        numberInput.setGravity(Gravity.TOP | Gravity.START);
        numberInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        numberInput.setHint(R.string.input_hint);
        numberInput.setTextSize(18);
        content.addView(numberInput, matchWrap());

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        addTopMargin(content, buttons, 16);

        startButton = new Button(this);
        startButton.setText(R.string.find_partition);
        buttons.addView(startButton, new LinearLayout.LayoutParams(
                0, dp(52), 1f));

        pauseButton = new Button(this);
        pauseButton.setText(R.string.pause);
        pauseButton.setEnabled(false);
        LinearLayout.LayoutParams pauseParams = new LinearLayout.LayoutParams(
                0, dp(52), 1f);
        pauseParams.setMargins(dp(10), 0, 0, 0);
        buttons.addView(pauseButton, pauseParams);

        statusView = new TextView(this);
        statusView.setTextIsSelectable(true);
        statusView.setTextColor(0xFF17212B);
        statusView.setTextSize(16);
        statusView.setPadding(dp(14), dp(14), dp(14), dp(14));
        statusView.setBackgroundColor(0xFFEEF3F7);
        addTopMargin(content, statusView, 24);

        TextView note = new TextView(this);
        note.setText(R.string.note);
        note.setTextColor(0xFF425466);
        note.setTextSize(14);
        addTopMargin(content, note, 16);

        setContentView(scrollView);
        startButton.setOnClickListener(view -> startSearch());
        pauseButton.setOnClickListener(view -> pauseSearch());
    }

    private void startSearch() {
        String input = numberInput.getText().toString().trim();
        if (!input.matches("[0-9]+")) {
            statusView.setText(R.string.invalid_digits);
            return;
        }

        final BigInteger number;
        try {
            number = new BigInteger(input);
        } catch (NumberFormatException exception) {
            statusView.setText(R.string.invalid_digits);
            return;
        }
        if (number.compareTo(MINIMUM) <= 0 || number.testBit(0)) {
            statusView.setText(R.string.invalid_even);
            return;
        }

        String normalized = number.toString();
        BigInteger candidate = normalized.equals(savedInput) && savedCandidate != null
                ? savedCandidate
                : THREE;
        savedInput = normalized;
        savedCandidate = candidate;
        pauseRequested.set(false);
        searchRunning = true;
        setSearchingUi(true);
        statusView.setText(R.string.starting);

        executor.execute(() -> runSearch(normalized, number, candidate));
    }

    private void runSearch(String input, BigInteger number, BigInteger startCandidate) {
        try {
            checkpointStore.beginSearch(input, startCandidate);
            GoldbachSearch.Partition partition = GoldbachSearch.findPartition(
                    number,
                    startCandidate,
                    pauseRequested,
                    (nextCandidate, checked) -> {
                        try {
                            checkpointStore.saveCandidate(nextCandidate);
                        } catch (IOException exception) {
                            throw new IllegalStateException(exception);
                        }
                        postStatus(getString(
                                R.string.search_progress,
                                nextCandidate.toString(),
                                checked.toString()));
                    });
            checkpointStore.clearCandidate();
            savedCandidate = null;
            if (partition == null) {
                postFinished(getString(R.string.counterexample, input));
            } else {
                postFinished(getString(
                        R.string.found,
                        partition.left.toString(),
                        partition.right.toString(),
                        input));
            }
        } catch (GoldbachSearch.SearchPausedException exception) {
            BigInteger nextCandidate = exception.candidate == null
                    ? startCandidate
                    : exception.candidate;
            try {
                checkpointStore.saveCandidate(nextCandidate);
                savedCandidate = nextCandidate;
                postFinished(getString(
                        R.string.paused, nextCandidate.toString()));
            } catch (IOException ioException) {
                postError(ioException);
            }
        } catch (IOException | RuntimeException exception) {
            postError(exception);
        }
    }

    private void pauseSearch() {
        if (!searchRunning) {
            return;
        }
        pauseRequested.set(true);
        statusView.setText(R.string.pausing);
    }

    private void postStatus(String message) {
        mainHandler.post(() -> {
            if (!activityDestroyed && searchRunning && !pauseRequested.get()) {
                statusView.setText(message);
            }
        });
    }

    private void postFinished(String message) {
        mainHandler.post(() -> {
            if (activityDestroyed) {
                return;
            }
            searchRunning = false;
            setSearchingUi(false);
            statusView.setText(message);
        });
    }

    private void postError(Exception exception) {
        mainHandler.post(() -> {
            if (activityDestroyed) {
                return;
            }
            searchRunning = false;
            setSearchingUi(false);
            statusView.setText(getString(
                    R.string.search_error,
                    exception.getMessage() == null
                            ? exception.getClass().getSimpleName()
                            : exception.getMessage()));
        });
    }

    private void setSearchingUi(boolean searching) {
        startButton.setEnabled(!searching);
        pauseButton.setEnabled(searching);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private void addTopMargin(LinearLayout parent, View child, int marginDp) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(marginDp);
        parent.addView(child, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        if (searchRunning) {
            pauseRequested.set(true);
        }
        executor.shutdownNow();
        super.onDestroy();
    }

    private static final class Checkpoint {
        final String input;
        final BigInteger candidate;

        Checkpoint(String input, BigInteger candidate) {
            this.input = input;
            this.candidate = candidate;
        }
    }

    private static final class CheckpointStore {
        private final AtomicFile inputFile;
        private final AtomicFile candidateFile;

        CheckpointStore(File directory) {
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IllegalStateException("Could not create app-private checkpoint directory");
            }
            inputFile = new AtomicFile(new File(directory, "input"));
            candidateFile = new AtomicFile(new File(directory, "candidate"));
        }

        synchronized Checkpoint load() throws IOException {
            String input = read(inputFile);
            String candidateText = read(candidateFile);
            BigInteger candidate = candidateText.isEmpty()
                    ? null
                    : new BigInteger(candidateText);
            return new Checkpoint(input, candidate);
        }

        synchronized void beginSearch(String input, BigInteger candidate) throws IOException {
            write(candidateFile, "");
            write(inputFile, input);
            saveCandidate(candidate);
        }

        synchronized void saveCandidate(BigInteger candidate) throws IOException {
            write(candidateFile, candidate.toString());
        }

        synchronized void clearCandidate() throws IOException {
            write(candidateFile, "");
        }

        private String read(AtomicFile file) throws IOException {
            try (ByteArrayOutputStream output = new ByteArrayOutputStream();
                 java.io.FileInputStream input = file.openRead()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = input.read(buffer)) != -1) {
                    output.write(buffer, 0, bytesRead);
                }
                return output.toString(StandardCharsets.UTF_8.name());
            } catch (FileNotFoundException exception) {
                return "";
            }
        }

        private void write(AtomicFile file, String value) throws IOException {
            FileOutputStream output = file.startWrite();
            try {
                output.write(value.getBytes(StandardCharsets.UTF_8));
                file.finishWrite(output);
            } catch (IOException exception) {
                file.failWrite(output);
                throw exception;
            }
        }
    }
}
