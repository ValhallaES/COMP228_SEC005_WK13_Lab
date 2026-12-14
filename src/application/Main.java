package application;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

public class Main extends Application {

	private final Hashtable<Integer, List<Integer>> lottoResults = new Hashtable<>();
	private Spinner<Integer> minSpinner;
	private Spinner<Integer> maxSpinner;
	private Spinner<Integer> quantitySpinner;
	private Spinner<Integer> runsSpinner;
	private Button generateButton;
	private Button loadButton;
	private TextArea log;
	private Label status;
	private Label result;

	@Override
	public void start(Stage stage) {
		minSpinner = createSpinner(0, 100, 1);
		maxSpinner = createSpinner(0, 100, 42);
		quantitySpinner = createSpinner(1, 10, 6);
		runsSpinner = createSpinner(1, 5, 1);

		GridPane form = new GridPane();
		form.setHgap(10);
		form.setVgap(10);
		form.setPadding(new Insets(15));
		form.add(formLabel("Minimum number:"), 0, 0);
		form.add(minSpinner, 1, 0);
		form.add(formLabel("Maximum number:"), 0, 1);
		form.add(maxSpinner, 1, 1);
		form.add(formLabel("Quantity of balls:"), 0, 2);
		form.add(quantitySpinner, 1, 2);
		form.add(formLabel("Number of runs (1-5):"), 0, 3);
		form.add(runsSpinner, 1, 3);

		TitledPane lottoBox = new TitledPane("Quick Pick Lotto", form);
		lottoBox.setCollapsible(false);

		generateButton = new Button("Generate Lotto Numbers");
		generateButton.setOnAction(new GenerateHandlerClass());
		loadButton = new Button("Load From Database");
		loadButton.setOnAction(new LoadHandlerClass());
		HBox buttons = new HBox(10, generateButton, loadButton);
		buttons.setAlignment(Pos.CENTER);

		log = new TextArea();
		log.setEditable(false);
		log.setPrefRowCount(8);

		status = new Label("Ready.");

		Label resultTitle = new Label("Your lotto numbers are:");
		resultTitle.setFont(Font.font("System", 16));
		result = new Label("-");
		result.setFont(Font.font("System", FontWeight.BOLD, 22));

		VBox root = new VBox(12, lottoBox, buttons, new Label("Thread log:"), log, status, resultTitle, result);
		root.setAlignment(Pos.TOP_CENTER);
		root.setPadding(new Insets(20));

		stage.setTitle("Lotto Number Generator");
		stage.setScene(new Scene(root, 620, 680));
		stage.show();
	}

	private class GenerateHandlerClass implements EventHandler<ActionEvent> {
		@Override
		public void handle(ActionEvent event) {
			generateLotto();
		}
	}

	private class LoadHandlerClass implements EventHandler<ActionEvent> {
		@Override
		public void handle(ActionEvent event) {
			loadFromDatabase();
		}
	}

	private Spinner<Integer> createSpinner(int min, int max, int initial) {
		Spinner<Integer> spinner = new Spinner<>(min, max, initial);
		spinner.setEditable(true);
		spinner.setPrefWidth(120);
		return spinner;
	}

	private Label formLabel(String text) {
		Label label = new Label(text);
		label.setFont(Font.font("System", FontWeight.BOLD, 14));
		label.setStyle("-fx-text-fill: #3a2fb0;");
		return label;
	}

	private int readSpinner(Spinner<Integer> spinner) {
		return Integer.parseInt(spinner.getEditor().getText().trim());
	}
	private void generateLotto() {
		int min;
		int max;
		int quantity;
		int runs;
		try {
			min = readSpinner(minSpinner);
			max = readSpinner(maxSpinner);
			quantity = readSpinner(quantitySpinner);
			runs = readSpinner(runsSpinner);
		} catch (NumberFormatException e) {
			status.setText("Failed: Please enter whole numbers only.");
			return;
		}
		if (min < 0 || max > 100 || min >= max) {
			status.setText("Failed: Numbers must be within 0-100 and minimum must be less than maximum.");
			return;
		}
		if (quantity < 1 || quantity > max - min + 1) {
			status.setText("Failed: Quantity must be between 1 and " + (max - min + 1) + ".");
			return;
		}
		if (runs < 1 || runs > 5) {
			status.setText("Failed: Number of runs must be between 1 and 5.");
			return;
		}
		setBusy(true);
		lottoResults.clear();
		log.clear();
		result.setText("-");
		status.setText("Running " + runs + " lotto thread(s)...");

		AtomicInteger finished = new AtomicInteger();
		for (int i = 1; i <= runs; i++) {
			startRun(i, runs, min, max, quantity, finished);
		}
	}
	private void startRun(int runNumber, int totalRuns, int min, int max, int quantity, AtomicInteger finished) {
		Task<List<Integer>> task = new Task<List<Integer>>() {
			private String threadName;
			@Override
			protected List<Integer> call() throws Exception {
				threadName = Thread.currentThread().getName();
				List<Integer> numbers = RandomNos.generateLottoNumbers(quantity, min, max);
				lottoResults.put(runNumber, numbers);
				Thread.sleep(500L * runNumber);
				LottoDatabase.saveResult(runNumber, threadName, format(numbers));
				return numbers;
			}
			@Override
			protected void succeeded() {
				log.appendText("Run " + runNumber + " [" + threadName + "]: " + getValue() + " saved to database\n");
				result.setText(format(getValue()));
				checkFinished();
			}
			@Override
			protected void failed() {
				log.appendText("Run " + runNumber + " [" + threadName + "]: FAILED - " + error(getException()) + "\n");
				checkFinished();
			}
			private void checkFinished() {
				if (finished.incrementAndGet() == totalRuns) {
					log.appendText("Hashtable lottoResults: " + lottoResults + "\n");
					status.setText("Completed " + totalRuns + " run(s).");
					setBusy(false);
				}
			}
		};

		Thread thread = new Thread(task, "Lotto-Thread-" + runNumber);
		thread.setDaemon(true);
		thread.start();
	}
	private void loadFromDatabase() {
		setBusy(true);
		status.setText("Loading results from database...");

		Task<Hashtable<Integer, String>> task = new Task<Hashtable<Integer, String>>() {
			@Override
			protected Hashtable<Integer, String> call() throws Exception {
				return LottoDatabase.loadResults();
			}
			@Override
			protected void succeeded() {
				Hashtable<Integer, String> saved = getValue();
				List<Integer> ids = new ArrayList<>(saved.keySet());
				Collections.sort(ids);
				log.clear();
				log.appendText("Data loaded into Hashtable from MySQL database (" + saved.size() + " rows):\n");
				for (Integer id : ids) {
					log.appendText("ID " + id + ": " + saved.get(id) + "\n");
				}
				status.setText("Loaded " + saved.size() + " result(s) from database.");
				setBusy(false);
			}

			@Override
			protected void failed() {
				status.setText("Failed: " + error(getException()));
				setBusy(false);
			}
		};
		Thread thread = new Thread(task, "Lotto-Load-Thread");
		thread.setDaemon(true);
		thread.start();
	}

	private void setBusy(boolean busy) {
		generateButton.setDisable(busy);
		loadButton.setDisable(busy);
	}

	private String format(List<Integer> numbers) {
		String text = numbers.toString();
		return text.substring(1, text.length() - 1);
	}

	private String error(Throwable t) {
		if (t instanceof SQLException) {
			return "Database is unavailable. Please check MySQL and try again.";
		}
		return t.getMessage();
	}

	public static void main(String[] args) {
		Locale.setDefault(Locale.ENGLISH);
		launch(args);
	}
}
