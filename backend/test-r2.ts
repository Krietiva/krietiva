import 'dotenv/config';
import { S3Client, PutObjectCommand } from '@aws-sdk/client-s3';
import { getSignedUrl } from '@aws-sdk/s3-request-presigner';

console.log('🧪 Testing R2 Configuration...\n');

// Load environment
const R2_ACCOUNT_ID = process.env.R2_ACCOUNT_ID;
const R2_ACCESS_KEY_ID = process.env.R2_ACCESS_KEY_ID;
const R2_SECRET_ACCESS_KEY = process.env.R2_SECRET_ACCESS_KEY;
const R2_BUCKET_NAME = process.env.R2_BUCKET_NAME;
const R2_PUBLIC_BASE_URL = process.env.R2_PUBLIC_BASE_URL;

console.log('Configuration:');
console.log(`  Account ID: ${R2_ACCOUNT_ID}`);
console.log(`  Bucket: ${R2_BUCKET_NAME}`);
console.log(`  Public URL: ${R2_PUBLIC_BASE_URL}\n`);

// Initialize S3 Client for R2
const r2Client = new S3Client({
  region: 'auto',
  endpoint: `https://${R2_ACCOUNT_ID}.r2.cloudflarestorage.com`,
  credentials: {
    accessKeyId: R2_ACCESS_KEY_ID!,
    secretAccessKey: R2_SECRET_ACCESS_KEY!,
  },
});

async function testPresignedUrl() {
  try {
    console.log('📝 Generating presigned upload URL...');
    
    const key = `test-uploads/${Date.now()}-test.jpg`;
    const command = new PutObjectCommand({
      Bucket: R2_BUCKET_NAME,
      Key: key,
      ContentType: 'image/jpeg',
    });

    const uploadUrl = await getSignedUrl(r2Client, command, { expiresIn: 900 });
    const publicUrl = `${R2_PUBLIC_BASE_URL}/${key}`;

    console.log('✅ Presigned URL generated successfully!\n');
    console.log('Upload URL (truncated):');
    console.log(`  ${uploadUrl.substring(0, 100)}...\n`);
    console.log('Public URL:');
    console.log(`  ${publicUrl}\n`);
    
    console.log('🧪 Testing upload to R2...');
    const testData = Buffer.from('Hello from R2 test!');
    
    const response = await fetch(uploadUrl, {
      method: 'PUT',
      body: testData,
      headers: {
        'Content-Type': 'image/jpeg',
      },
    });

    if (response.ok) {
      console.log('✅ Upload successful!');
      console.log(`   Status: ${response.status} ${response.statusText}`);
      console.log(`   File accessible at: ${publicUrl}\n`);
      
      console.log('🧪 Testing public access...');
      const publicResponse = await fetch(publicUrl);
      if (publicResponse.ok) {
        console.log('✅ Public access works!');
        console.log(`   Status: ${publicResponse.status} ${publicResponse.statusText}\n`);
      } else {
        console.log(`⚠️  Public access failed: ${publicResponse.status} ${publicResponse.statusText}`);
        console.log('   This may be normal if the bucket is not public\n');
      }
    } else {
      console.log(`❌ Upload failed: ${response.status} ${response.statusText}`);
      const errorText = await response.text();
      console.log(`   Error: ${errorText}\n`);
      
      if (response.status === 403 || response.status === 0) {
        console.log('💡 This looks like a CORS issue!');
        console.log('   Make sure CORS is configured on the R2 bucket.');
        console.log('   See R2_CORS_SETUP_INSTRUCTIONS.md\n');
      }
    }

    console.log('=' .repeat(60));
    console.log('Test complete!');
    console.log('=' .repeat(60));
  } catch (error: any) {
    console.error('❌ Test failed:', error.message);
    console.error('\nFull error:', error);
    process.exit(1);
  }
}

testPresignedUrl();
