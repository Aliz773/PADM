using System.Net;
using System.Net.Http;
using System.Text.Json;

namespace Padm.App.Services;

public sealed record UpdateCheckResult(
    bool HasUpdate,
    bool LatestHasWindowsAsset,
    bool LatestIsNewer,
    string LatestTag,
    string? ReleaseUrl,
    string? AssetName,
    string? AssetUrl,
    string? Notes);

public sealed class UpdateService
{
    private const string ReleasesApi = "https://api.github.com/repos/Aliz773/PADM/releases?per_page=20";
    private static readonly HttpClient Http = CreateClient();

    public async Task<UpdateCheckResult?> CheckAsync(Version current, CancellationToken cancellationToken)
    {
        using var response = await Http.GetAsync(ReleasesApi, cancellationToken).ConfigureAwait(false);
        if (response.StatusCode == HttpStatusCode.NotFound)
        {
            return null;
        }

        response.EnsureSuccessStatusCode();
        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken).ConfigureAwait(false);
        using var document = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken).ConfigureAwait(false);

        if (document.RootElement.ValueKind != JsonValueKind.Array)
        {
            return null;
        }

        ReleaseInfo? latest = null;
        ReleaseInfo? latestWindows = null;

        foreach (var release in document.RootElement.EnumerateArray())
        {
            if (release.TryGetProperty("draft", out var draft) && draft.GetBoolean())
            {
                continue;
            }

            var tag = release.TryGetProperty("tag_name", out var tagElement) ? tagElement.GetString() ?? "" : "";
            var version = ParseVersion(tag);
            if (version is null)
            {
                continue;
            }

            var url = release.TryGetProperty("html_url", out var urlElement) ? urlElement.GetString() : null;
            var notes = release.TryGetProperty("body", out var bodyElement) ? bodyElement.GetString() : null;

            string? assetName = null;
            string? assetUrl = null;
            if (release.TryGetProperty("assets", out var assets) && assets.ValueKind == JsonValueKind.Array)
            {
                foreach (var asset in assets.EnumerateArray())
                {
                    var name = asset.TryGetProperty("name", out var nameElement) ? nameElement.GetString() ?? "" : "";
                    if (!IsWindowsAsset(name))
                    {
                        continue;
                    }

                    assetName = name;
                    assetUrl = asset.TryGetProperty("browser_download_url", out var downloadElement)
                        ? downloadElement.GetString()
                        : null;
                    break;
                }
            }

            var info = new ReleaseInfo(version, tag, url, assetName, assetUrl, notes);
            if (latest is null || info.Version > latest.Version)
            {
                latest = info;
            }

            if (assetUrl is not null && (latestWindows is null || info.Version > latestWindows.Version))
            {
                latestWindows = info;
            }
        }

        if (latest is null)
        {
            return null;
        }

        var effective = latestWindows ?? latest;
        var hasUpdate = latestWindows is not null && latestWindows.Version > current;

        return new UpdateCheckResult(
            hasUpdate,
            latestWindows is not null && latestWindows.Version >= latest.Version,
            latest.Version > current,
            latest.Tag,
            effective.ReleaseUrl,
            effective.AssetName,
            effective.AssetUrl,
            effective.Notes);
    }

    private static bool IsWindowsAsset(string name)
    {
        if (string.IsNullOrWhiteSpace(name))
        {
            return false;
        }

        var lower = name.ToLowerInvariant();
        return lower.Contains("windows", StringComparison.Ordinal) ||
               lower.EndsWith(".exe", StringComparison.Ordinal) ||
               lower.EndsWith(".msi", StringComparison.Ordinal) ||
               lower.EndsWith(".msix", StringComparison.Ordinal);
    }

    private static Version? ParseVersion(string tag)
    {
        var value = tag.Trim().TrimStart('v', 'V');
        var dash = value.IndexOf('-');
        if (dash >= 0)
        {
            value = value[..dash];
        }

        return Version.TryParse(value, out var version) ? version : null;
    }

    private static HttpClient CreateClient()
    {
        var client = new HttpClient { Timeout = TimeSpan.FromSeconds(15) };
        client.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", "PADM-Windows/1.1");
        client.DefaultRequestHeaders.TryAddWithoutValidation("Accept", "application/vnd.github+json");
        return client;
    }

    private sealed record ReleaseInfo(
        Version Version,
        string Tag,
        string? ReleaseUrl,
        string? AssetName,
        string? AssetUrl,
        string? Notes);
}
