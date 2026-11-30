package goblinbob.mobends.lab.cli;

import goblinbob.mobends.lab.compare.ComparisonReport;
import goblinbob.mobends.lab.compare.PoseComparator;
import goblinbob.mobends.lab.scenarios.Animators;
import goblinbob.mobends.lab.scenarios.Scenarios;
import goblinbob.mobends.lab.sim.KumoSession;
import goblinbob.mobends.lab.sim.Scenario;
import goblinbob.mobends.lab.trace.PoseTrace;
import goblinbob.mobends.lab.trace.TraceIO;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Runs every scenario whose entity has a KUMO animator and prints the parity report against the
 * golden trace. Usage: CompareKumo [--legacy] &lt;golden-dir&gt; [entity/scenario ...]
 * <p>
 * With {@code --legacy}, the legacy resource pack's animators run instead (against
 * {@code golden/legacy}, see RecordGolden).
 */
public class CompareKumo
{
    public static void main(String[] args) throws Exception
    {
        boolean legacy = args.length > 0 && args[0].equals("--legacy");
        if (legacy)
        {
            args = java.util.Arrays.copyOfRange(args, 1, args.length);
        }
        Path root = Paths.get(args[0]);
        for (Scenario scenario : Scenarios.all())
        {
            String animator = legacy ? Animators.legacyForKind(scenario.kind) : Animators.forKind(scenario.kind);
            if (animator == null) continue;
            if (args.length > 1 && !matches(scenario, args)) continue;

            PoseTrace golden = TraceIO.read(TraceIO.fileFor(root, scenario.kind.id(), scenario.name));
            PoseTrace actual = new KumoSession(scenario, KumoSession.loadAnimator(animator)).run();
            actual.retainBonesOf(golden);
            ComparisonReport report = PoseComparator.compare(scenario.id(), golden, actual);
            System.out.println(report.toMarkdown());

            Path dump = root.getParent().resolve("build").resolve("kumo-traces").resolve(scenario.kind.id()).resolve(scenario.name + ".json.gz");
            TraceIO.write(actual, dump);
        }
    }

    private static boolean matches(Scenario scenario, String[] args)
    {
        for (int i = 1; i < args.length; i++)
        {
            if (scenario.id().equals(args[i]) || scenario.kind.id().equals(args[i])) return true;
        }
        return false;
    }
}
