package doc;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Generates a standalone Word document that explains the whole project and every class.
 * Run from project root:
 *
 * mvn -DskipTests exec:java -Dexec.mainClass=doc.ProjectExplanationDocx
 */
public final class ProjectExplanationDocx {

  public static void main(String[] args) throws IOException {
    Path out = Path.of("PROJECT_EXPLANATION_AR.docx");
    try (XWPFDocument doc = new XWPFDocument()) {
      addTitle(doc, "شرح المشروع من الألف إلى الياء — RR vs SJF Scheduling Simulator");
      addParagraph(doc, "هذا الملف تم توليده تلقائيًا داخل المشروع لشرح كل جزء بالتفصيل، ولماذا كل Class موجودة وماذا تفعل.", true);
      addParagraph(doc, "المشروع: محاكي CPU Scheduling بواجهة JavaFX للمقارنة بين Round Robin و SJF و SRTF.", false);

      addHeading(doc, "1) المتطلبات والتشغيل", 14);
      addBullet(doc, "Java: 17");
      addBullet(doc, "JavaFX: 21.x");
      addBullet(doc, "Maven: لإدارة الاعتمادات والبناء والتشغيل");
      addParagraph(doc, "أوامر التشغيل:", true);
      addCodeBlock(doc, "mvn clean test\nmvn clean javafx:run");

      addHeading(doc, "2) شكل المشروع (Packages) — نظرة عامة", 14);
      addBullet(doc, "gui: واجهة المستخدم (JavaFX).");
      addBullet(doc, "scheduler: خوارزميات الجدولة (RR / SJF / SRTF).");
      addBullet(doc, "model: كائنات البيانات الأساسية (Process / ScheduleResult).");
      addBullet(doc, "metrics: حساب WT/TAT/RT بعد اكتمال الجدولة.");
      addBullet(doc, "util: أدوات مساعدة مثل Input Validation.");

      addHeading(doc, "3) تدفق التشغيل (Runtime Flow)", 14);
      addParagraph(doc,
          "الفكرة: البرنامج يبدأ من MainApp (JavaFX Application)، يبني الواجهة عن طريق MainController، "
              + "ثم المستخدم يدخل البيانات ويضغط Run Simulation فيتم التحقق من الإدخال ثم تشغيل 3 خوارزميات على نفس البيانات، "
              + "ثم تحديث الرسومات والجداول والمتوسطات.", false);
      addCodeBlock(doc,
          "MainApp.main()\n"
              + "  -> launch()\n"
              + "     -> start(stage)\n"
              + "        -> new MainController()\n"
              + "           -> buildView()\n"
              + "        -> stage.show()\n"
              + "\n"
              + "User clicks Run Simulation\n"
              + "  -> MainController.runSimulation()\n"
              + "     -> InputValidator.validateForSimulation()\n"
              + "     -> RoundRobinScheduler.schedule(...)\n"
              + "     -> SJFScheduler.schedule(...)\n"
              + "     -> SRTFScheduler.schedule(...)\n"
              + "     -> MetricsCalculator.populateMetrics(...) لكل Result\n"
              + "     -> تحديث Gantt + Tables + Comparison + Conclusion/Analysis");

      addHeading(doc, "4) شرح كل Class: لماذا و ماذا تفعل", 16);

      addHeading(doc, "A) Package: gui (واجهة المستخدم)", 14);
      addClassSection(doc,
          "gui.MainApp",
          "لماذا موجود؟",
          "لأنه نقطة البداية لتطبيق JavaFX. أي برنامج JavaFX يحتاج كلاس يرث Application ويبدأ منه عرض الواجهة.",
          "ماذا يفعل؟",
          "ينشئ MainController، يضع View داخل Scene، ثم يجهز الـ Stage ويعرضه (full screen/maximized).");

      addClassSection(doc,
          "gui.MainController",
          "لماذا موجود؟",
          "هذا هو \"Controller\" الرئيسي الذي يبني الشاشة بالكامل (بدون FXML) ويحتوي على منطق الأزرار والربط بين UI والخوارزميات.",
          "ماذا يفعل؟",
          "يبني Panels (Input, Process Table, Buttons, Ready Queue, Gantt, Results, Comparison, Conclusion/Analysis) "
              + "ثم عند تشغيل المحاكاة: يجمع المدخلات، يتحقق منها، يشغل RR/SJF/SRTF، يحدث النتائج، ويتيح التصدير إلى Word (تقرير النتائج).");

      addClassSection(doc,
          "gui.GanttChartPanel",
          "لماذا موجود؟",
          "لفصل رسم مخطط جانت (Gantt Chart) عن بقية الواجهة. هذا يجعل الكود أوضح وإعادة الاستخدام أسهل (ثلاث لوحات: RR/SJF/SRTF).",
          "ماذا يفعل؟",
          "يرسم Blocks من ScheduleResult على Canvas، ويحوّل الزمن إلى Pixels، ويعيد الرسم تلقائيًا عند تغيير حجم النافذة.");

      addClassSection(doc,
          "gui.ResultsTable",
          "لماذا موجود؟",
          "لعرض نتائج WT/TAT/RT في جدول لكل خوارزمية بطريقة موحدة.",
          "ماذا يفعل؟",
          "يقرأ processMetrics من ScheduleResult، يرتبها حسب Process ID، ويضيف صف Average في النهاية.");

      addHeading(doc, "B) Package: model (نماذج البيانات)", 14);
      addClassSection(doc,
          "model.Process",
          "لماذا موجود؟",
          "لتجميع بيانات العملية في كائن واحد بدل تمرير قيم منفصلة في كل مكان.",
          "ماذا يفعل؟",
          "يخزن processId و arrivalTime و burstTime. ويستخدم equals/hashCode بناءً على الـ ID (لذلك يجب أن تكون IDs فريدة).");

      addClassSection(doc,
          "model.ScheduleResult",
          "لماذا موجود؟",
          "لأن كل Scheduler يحتاج يرجع نتيجة موحدة يمكن للـ GUI أن تعرضها (Gantt + Metrics + Averages).",
          "ماذا يفعل؟",
          "يخزن: Gantt blocks، أزمنة أول تشغيل/الاكتمال لكل عملية، snapshots للـ ready queue (RR فقط)، "
              + "و processMetrics والمتوسطات بعد حسابها في MetricsCalculator.");

      addHeading(doc, "C) Package: scheduler (الخوارزميات)", 14);
      addClassSection(doc,
          "scheduler.Scheduler",
          "لماذا موجود؟",
          "Interface لتوحيد شكل أي خوارزمية جدولة في المشروع.",
          "ماذا يفعل؟",
          "يعرّف دالة schedule(processes, timeQuantum) التي تعيد ScheduleResult.");

      addClassSection(doc,
          "scheduler.RoundRobinScheduler",
          "لماذا موجود؟",
          "لتنفيذ خوارزمية Round Robin (تقسيم الزمن إلى quantum وتحقيق عدالة أعلى).",
          "ماذا يفعل؟",
          "يحاكي التنفيذ tick-by-tick، يدير ready queue باستخدام Deque، يسجل ReadyQueueSnapshot كل tick، "
              + "وينتج Gantt blocks + أزمنة البداية والاكتمال ثم يطلب من MetricsCalculator حساب WT/TAT/RT.");

      addClassSection(doc,
          "scheduler.SJFScheduler",
          "لماذا موجود؟",
          "لتنفيذ خوارزمية SJF غير السابقة (Non-preemptive) التي تختار أقل Burst من العمليات المتاحة.",
          "ماذا يفعل؟",
          "يجمع العمليات التي وصلت في PriorityQueue مرتبة حسب burst ثم arrival ثم ID، "
              + "وعند كل اختيار يشغل العملية للنهاية (بدون تقطيع) ويضيف بلوك واحد في Gantt.");

      addClassSection(doc,
          "scheduler.SRTFScheduler",
          "لماذا موجود؟",
          "لتنفيذ SRTF (النسخة السابقة من SJF) حيث يتم اختيار أقل Remaining Time كل وحدة زمن.",
          "ماذا يفعل؟",
          "يحاكي tick-by-tick، يحتفظ بجدول remaining لكل عملية، يستخدم PriorityQueue على remaining، "
              + "ويقوم بعمل preemption طبيعي عندما تظهر عمليات أقصر.");

      addHeading(doc, "D) Package: metrics (حساب المؤشرات)", 14);
      addClassSection(doc,
          "metrics.MetricsCalculator",
          "لماذا موجود؟",
          "لفصل مرحلة \"الجدولة\" عن مرحلة \"حساب المؤشرات\". الخوارزمية تنتج أزمنة، ثم هذا الكلاس يحولها إلى WT/TAT/RT.",
          "ماذا يفعل؟",
          "يحساب لكل Process: TAT=completion-arrival, WT=TAT-burst, RT=firstStart-arrival، "
              + "ثم يحسب المتوسطات ويضعها داخل ScheduleResult.");

      addHeading(doc, "E) Package: util (مساعدات)", 14);
      addClassSection(doc,
          "util.InputValidator",
          "لماذا موجود؟",
          "لمنع تشغيل محاكاة على بيانات غلط (IDs فاضية/متكررة، أرقام سلبية، quantum غير صالح...).",
          "ماذا يفعل؟",
          "يجمع أخطاء مفهومة للمستخدم، وإذا كانت البيانات صحيحة يرجّع قائمة Processes جاهزة + قيمة quantum كأرقام.");

      addHeading(doc, "5) ملاحظات مهمة", 14);
      addBullet(doc, "الزمن يتم تمثيله بوحدات صحيحة (integer ticks).");
      addBullet(doc, "Time Quantum يستخدمه RR فقط، و SJF/SRTF يتجاهلونه.");
      addBullet(doc, "Tie-breaking موجود لتحديد السلوك عند تساوي القيم (arrival/burst).");
      addBullet(doc, "الـ GUI تدعم تصدير تقرير نتائج المحاكاة إلى Word (من داخل الواجهة).");

      addParagraph(doc, "انتهى.", true);

      try (OutputStream os = Files.newOutputStream(out)) {
        doc.write(os);
      }
    }
    System.out.println("Generated: " + out.toAbsolutePath());
  }

  private static void addTitle(XWPFDocument doc, String text) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(ParagraphAlignment.CENTER);
    XWPFRun r = p.createRun();
    r.setBold(true);
    r.setFontSize(20);
    r.setText(text);
  }

  private static void addHeading(XWPFDocument doc, String text, int size) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(ParagraphAlignment.RIGHT);
    XWPFRun r = p.createRun();
    r.setBold(true);
    r.setFontSize(size);
    r.setText(text);
  }

  private static void addParagraph(XWPFDocument doc, String text, boolean bold) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(ParagraphAlignment.RIGHT);
    XWPFRun r = p.createRun();
    r.setBold(bold);
    r.setFontSize(12);
    r.setText(text);
  }

  private static void addBullet(XWPFDocument doc, String text) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(ParagraphAlignment.RIGHT);
    p.setStyle("ListParagraph");
    XWPFRun r = p.createRun();
    r.setFontSize(12);
    r.setText("• " + text);
  }

  private static void addCodeBlock(XWPFDocument doc, String code) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(ParagraphAlignment.LEFT);
    XWPFRun r = p.createRun();
    r.setFontFamily("Consolas");
    r.setFontSize(10);
    for (String line : code.split("\\R")) {
      r.setText(line);
      r.addBreak();
    }
  }

  private static void addClassSection(
      XWPFDocument doc,
      String className,
      String whyTitle,
      String whyText,
      String whatTitle,
      String whatText
  ) {
    addHeading(doc, "Class: " + className, 13);
    addParagraph(doc, whyTitle, true);
    addParagraph(doc, whyText, false);
    addParagraph(doc, whatTitle, true);
    addParagraph(doc, whatText, false);
  }
}

