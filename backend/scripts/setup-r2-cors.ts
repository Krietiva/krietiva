import 'dotenv/config';
import { S3Client, PutBucketCorsCommand } from '@aws-sdk/client-s3';

// Validate required environment variables
const requiredEnvVars = [
  'R2_ACCOUNT_ID',
  'R2_ACCESS_KEY_ID',
  'R2_SECRET_ACCESS_KEY',
  'R2_BUCKET_NAME',
] as const;

function validateEnv(): void {
  const missing: string[] = [];
  for (const varName of requiredEnvVars) {
    const value = process.env[varName];
    if (!value || value.startsWith('placeholder-')) {
      missing.push(varName);
    }
  }
  if (missing.length > 0) {
    console.error(`❌ Missing or invalid environment variables: ${missing.join(', ')}`);
    console.error('   Please configure these in your .env file with actual values.');
    process.exit(1);
  }
}

async function setupR2Cors(): Promise<void> {
  console.log('🔧 Configuring R2 bucket CORS...');

  validateEnv();

  const accountId = process.env.R2_ACCOUNT_ID!;
  const bucketName = process.env.R2_BUCKET_NAME!;

  // Initialize S3 client for R2
  const r2Client = new S3Client({
    region: 'auto',
    endpoint: `https://${accountId}.r2.cloudflarestorage.com`,
    credentials: {
      accessKeyId: process.env.R2_ACCESS_KEY_ID!,
      secretAccessKey: process.env.R2_SECRET_ACCESS_KEY!,
    },
  });

  // Configure CORS rules for direct client uploads via presigned URLs
  const corsCommand = new PutBucketCorsCommand({
    Bucket: bucketName,
    CORSConfiguration: {
      CORSRules: [
        {
          AllowedOrigins: ['*'],
          AllowedMethods: ['PUT', 'POST', 'GET', 'HEAD'],
          AllowedHeaders: ['Content-Type', 'Content-Length', 'x-amz-*'],
          MaxAgeSeconds: 3600,
        },
      ],
    },
  });

  try {
    await r2Client.send(corsCommand);
    console.log(`✅ R2 bucket CORS configured successfully`);
    console.log(`   Bucket: ${bucketName}`);
    console.log(`   Allowed methods: PUT, POST, GET, HEAD`);
    console.log(`   Allowed origins: * (all origins)`);
    console.log(`   Max age: 3600 seconds`);
  } catch (error: any) {
    console.error('❌ Failed to configure R2 CORS:', error.message);
    if (error.Code) {
      console.error(`   Error code: ${error.Code}`);
    }
    if (error.$metadata) {
      console.error(`   HTTP status: ${error.$metadata.httpStatusCode}`);
    }
    process.exit(1);
  }
}

setupR2Cors();
